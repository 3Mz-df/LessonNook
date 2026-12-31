from http.cookiejar import CookieJar
import json
import os
from pathlib import Path
import re
import secrets
import shutil
import subprocess
import sys
import tempfile
import time
from urllib.error import HTTPError, URLError
from urllib.request import HTTPCookieProcessor, ProxyHandler, Request, build_opener

ROOT = Path(__file__).resolve().parents[1]
DEPLOY = ROOT / "deploy"
MIGRATIONS = sorted((ROOT / "db" / "migrations").glob("*.sql"))
PORT = int(os.environ.get("EAMS_TEST_PORT", "18080"))
# 合成 MP4 文件头和数据，只用于验证上传、保存、Range 响应和数据卷。
VIDEO = bytes.fromhex("00000018667479706d703432000000006d70343269736f6d") + bytes(256)


def compose(project, *args, stdin=None, check=True):
    if not re.fullmatch(r"coursecreation-check-[0-9a-f]{8}-(clean|upgrade)", project):
        raise ValueError("Refusing to run the deployment check on a non-test Compose project")
    return subprocess.run(
        ["docker", "compose", "-p", project, "-f", str(DEPLOY / "compose.yaml"), *args],
        cwd=ROOT, input=stdin, check=check,
        stdout=subprocess.PIPE if stdin is not None else None,
    )


def sql(project, statement):
    result = compose(
        project, "exec", "-T", "db", "sh", "-c",
        'MYSQL_PWD="$(cat /run/secrets/mysql_root_password)" '
        'exec mysql --protocol=tcp -h127.0.0.1 -uroot --batch --skip-column-names eams',
        stdin=(statement + "\n").encode(),
    )
    return result.stdout.decode().replace("\r\n", "\n").strip()


class Site:
    def __init__(self):
        self.client = build_opener(ProxyHandler({}), HTTPCookieProcessor(CookieJar()))

    def request(self, url, method="GET", body=None, token=None, headers=None):
        headers = dict(headers or {})
        if token:
            headers["Authorization"] = f"Bearer {token}"
        if isinstance(body, dict):
            body = json.dumps(body).encode()
            headers["Content-Type"] = "application/json"
        request = Request(f"http://127.0.0.1:{PORT}{url}", data=body, headers=headers, method=method)
        with self.client.open(request, timeout=12) as response:
            return response.status, response.headers, response.read()

    def api(self, service, url, method="GET", body=None, token=None, headers=None):
        code, _, content = self.request(f"/api/{service}{url}", method, body, token, headers)
        response = json.loads(content)
        if code != 200 or response.get("code") != 200:
            raise RuntimeError(f"{method} /api/{service}{url}: application code {response.get('code')}")
        return response.get("data")

    def wait(self, path="/catalog/packages"):
        until = time.monotonic() + 120
        while time.monotonic() < until:
            try:
                self.api("course", path)
                status, _, body = self.request("/login")
                if status == 200 and b'id="app"' in body:
                    return
            except (URLError, TimeoutError, RuntimeError):
                pass
            time.sleep(2)
        raise RuntimeError("The web page and proxied API did not come up in time")


def expect(condition, description):
    if not condition:
        raise RuntimeError(description)


def setup_accounts(project, site):
    password = secrets.token_hex(16)
    users = {name: {"username": name, "password": password} for name in ("checkadmin", "checkcreator", "checklearner")}
    for credentials in users.values():
        site.api("system", "/system/user/register", "POST", credentials)
    sql(project, "UPDATE sys_user SET platform_role='ADMIN' WHERE username='checkadmin';")
    admin = site.api("system", "/system/user/admin-login", "POST", users["checkadmin"])
    creator = site.api("system", "/system/user/login", "POST", users["checkcreator"])
    application = site.api("system", "/system/creator-applications", "POST", {"reason": "Docker smoke test"}, creator)
    site.api("system", f"/system/creator-applications/{application}/review", "PUT", {"approved": True}, admin)
    creator = site.api("system", "/system/user/login", "POST", users["checkcreator"])
    learner = site.api("system", "/system/user/login", "POST", users["checklearner"])
    return creator, learner


def upload_course(site, creator):
    course = site.api("course", "/course", "POST", {"courseName": "Docker smoke test"}, creator)
    lesson = site.api("course", f"/course/{course}/lessons", "POST",
                      {"title": "Preview lesson", "sortOrder": 1, "previewEnabled": True}, creator)
    boundary = "kezuojian-test"
    body = (f'--{boundary}\r\nContent-Disposition: form-data; name="file"; filename="fixture.mp4"\r\n'
            'Content-Type: video/mp4\r\n\r\n').encode() + VIDEO + f"\r\n--{boundary}--\r\n".encode()
    site.api("course", f"/course/{course}/lessons/{lesson}/video", "PUT", body, creator,
             {"Content-Type": f"multipart/form-data; boundary={boundary}"})
    return course, lesson


def preview(site, course, lesson):
    status, headers, data = site.request(f"/api/course/catalog/courses/{course}/lessons/{lesson}/preview",
                                         headers={"Range": "bytes=0-31"})
    expect(status == 206 and headers.get("Content-Range") == f"bytes 0-31/{len(VIDEO)}"
           and data == VIDEO[:32], "Preview no longer returns the expected video range")


def learn(site, package, course, lesson, learner):
    site.api("course", f"/learning/packages/{package}/courses/{course}/enrollment", "PUT", token=learner)
    site.api("course", "/learning/session", "POST", token=learner)
    status, _, data = site.request(f"/api/course/learning/courses/{course}/lessons/{lesson}/video",
                                   headers={"Range": "bytes=0-31"})
    expect(status == 206 and data == VIDEO[:32], "Playback Cookie did not work through Nginx")
    site.api("course", f"/learning/courses/{course}/lessons/{lesson}/progress", "PUT",
             {"positionSeconds": 7, "completed": True}, learner)


def clean_install(project):
    compose(project, "up", "-d", "--no-build", "--wait", "--wait-timeout", "240")
    site = Site()
    site.wait("/catalog/courses")
    expect(sql(project, "SELECT COUNT(*) FROM app_schema_migration WHERE applied_at IS NOT NULL;") == str(len(MIGRATIONS)),
           "Fresh install did not apply every migration")
    creator, learner = setup_accounts(project, site)
    course, lesson = upload_course(site, creator)
    package = site.api("course", f"/creator/courses/{course}/free-share", "PUT", token=creator)
    preview(site, course, lesson)
    learn(site, package, course, lesson, learner)
    compose(project, "down")
    print("Clean install: registration, creator approval, upload, preview and learner playback passed.", flush=True)


def upgrade(project):
    site = Site()
    with tempfile.TemporaryDirectory() as temporary:
        override = Path(temporary) / "previous-schema.yaml"
        old_sql = Path(temporary) / "migrations"
        old_sql.mkdir()
        for path in MIGRATIONS[:-1]:
            (old_sql / path.name).write_bytes(path.read_bytes())
        # 运行同一个迁移入口，只让这个一次性容器看到 000–006，以重现旧版数据卷。
        override.write_text("services:\n  migrate:\n    volumes:\n      - "
                            + json.dumps(f"{old_sql.as_posix()}:/opt/kezuojian/migrations:ro") + "\n")
        compose(project, "up", "-d", "--no-build", "--wait", "--wait-timeout", "240", "db")
        compose(project, "-f", str(override), "run", "--rm", "--no-deps", "-T", "migrate")
    expect(sql(project, "SELECT COUNT(*) FROM app_schema_migration WHERE applied_at IS NOT NULL;") == str(len(MIGRATIONS) - 1),
           "The test database did not stop one migration before the current version")
    # 写入旧版业务行和对应文件，再启动新版容器。
    sql(project, """INSERT INTO sys_user (id, username, nickname, platform_role) VALUES
                     (1,'oldcreator','Old creator','CREATOR'), (2,'oldlearner','Old learner','LEARNER');
                     INSERT INTO edu_course (id,course_name,status,owner_user_id) VALUES (1,'Existing course',1,1);
                     INSERT INTO edu_package (id,package_name,description,price,status,owner_user_id)
                     VALUES (1,'Existing package','',0,1,1);
                     INSERT INTO edu_package_course (package_id,course_id) VALUES (1,1);
                     INSERT INTO edu_course_lesson (id,course_id,title,sort_order,preview_enabled,video_key)
                     VALUES (1,1,'Existing lesson',1,1,'11111111-1111-4111-8111-111111111111');
                     INSERT INTO edu_course_enrollment (id,user_id,course_id) VALUES (1,2,1);
                     INSERT INTO edu_lesson_progress (enrollment_id,lesson_id,position_seconds,completed) VALUES (1,1,7,1);""")
    compose(project, "run", "--rm", "--no-deps", "-T", "--entrypoint", "sh", "course",
            "-c", 'cat > /app/data/videos/11111111-1111-4111-8111-111111111111.mp4', stdin=VIDEO)
    previous = sql(project, "SELECT migration_name, checksum, applied_at FROM app_schema_migration ORDER BY migration_name;")
    compose(project, "up", "-d", "--no-build", "--wait", "--wait-timeout", "240")
    site.wait("/catalog/courses")
    migrated = sql(project, "SELECT migration_name, checksum, applied_at FROM app_schema_migration ORDER BY migration_name;")
    lines = migrated.splitlines()
    expect(len(lines) == len(MIGRATIONS) and migrated.startswith(previous + "\n" + MIGRATIONS[-1].name + "\t"),
           "Upgrade reran a historical migration or failed to apply the pending migration")
    expect(sql(project, "SELECT CONCAT(u.username,':',p.position_seconds,':',p.completed) "
               "FROM edu_lesson_progress p JOIN edu_course_enrollment e ON e.id=p.enrollment_id "
               "JOIN sys_user u ON u.id=e.user_id;") == "oldlearner:7:1", "Old learner and learning progress were not preserved")
    course = site.api("course", "/catalog/courses/1")
    expect(course["course"]["courseName"] == "Existing course", "Old course disappeared on upgrade")
    preview(site, 1, 1)
    compose(project, "down")
    compose(project, "up", "-d", "--no-build", "--wait", "--wait-timeout", "240")
    site.wait("/catalog/courses")
    expect(migrated == sql(project, "SELECT migration_name, checksum, applied_at FROM app_schema_migration ORDER BY migration_name;"),
           "Restart reapplied a migration")
    preview(site, 1, 1)
    print("Upgrade: only the pending migration ran; course, video, account and progress survived container recreation.", flush=True)


def main():
    if shutil.which("docker") is None:
        sys.exit("Docker Engine and the Compose plugin are required for the container check.")
    expect(len(MIGRATIONS) >= 2, "At least two migrations are needed for the upgrade check")
    os.environ.update(HTTP_PORT=str(PORT), BIND_ADDRESS="127.0.0.1", COURSECREATION_PUBLIC_SCHEME="http")
    run_id = secrets.token_hex(4)
    os.environ["COURSECREATION_VERSION"] = f"check-{run_id}"
    clean = f"coursecreation-check-{run_id}-clean"
    previous = f"coursecreation-check-{run_id}-upgrade"
    with tempfile.TemporaryDirectory() as secret_dir:
        os.environ["COURSECREATION_SECRET_DIR"] = Path(secret_dir).as_posix()
        subprocess.run([sys.executable, str(DEPLOY / "init-docker.py"), "--directory", secret_dir], check=True)
        try:
            compose(clean, "config", "--quiet")
            compose(clean, "build", "migrate", "system", "course", "web")
            clean_install(clean)
            upgrade(previous)
        except (OSError, RuntimeError, subprocess.CalledProcessError):
            for project in (clean, previous):
                compose(project, "logs", "--tail=100", check=False)
            raise
        finally:
            # 只清理本次随机命名的验收容器及其测试卷，不触碰用户的部署。
            for project in (clean, previous):
                compose(project, "down", "--volumes", check=False)


if __name__ == "__main__":
    main()

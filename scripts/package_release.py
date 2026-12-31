"""用 Maven 和 pnpm 构建课作间，然后只把部署所需的文件归档。"""

import argparse
import os
from pathlib import Path
import shutil
import subprocess
import tempfile
from zipfile import ZIP_DEFLATED, ZipFile


ROOT = Path(__file__).resolve().parents[1]
WEB = ROOT / "eams-web"
SERVICES = ("eams-system", "eams-course")
OUTPUT_DIR = ROOT / "target" / "release"
ARCHIVE_NAME = "kezuojian-single-host.zip"


def build(maven: str, pnpm: str, web_output: Path) -> None:
    # 前端产物必须请求同站的两个代理路径，避免本机 .env.local 覆盖它们。
    web_env = {
        **os.environ,
        "VITE_BASE_URL": "/",
        "VITE_SERVICE_BASE_URL": "/api/system",
        "VITE_OTHER_SERVICE_BASE_URL": '{"eams":"/api/course"}',
        "VITE_SOURCE_MAP": "N",
        "VITE_DEVTOOLS_ENABLED": "N",
    }
    modules = ",".join(f"eams-modules/{service}" for service in SERVICES)
    subprocess.run([maven, "-B", "-pl", modules, "-am", "package"], cwd=ROOT, check=True)
    subprocess.run([pnpm, "install", "--frozen-lockfile"], cwd=WEB, check=True)
    subprocess.run([pnpm, "build", "--outDir", str(web_output)], cwd=WEB, env=web_env, check=True)


def release_files(web_output: Path) -> dict[str, Path]:
    files = {
        "README.md": ROOT / "docs" / "deployment.md",
        "recovery.md": ROOT / "docs" / "recovery.md",
        "pilot.md": ROOT / "docs" / "pilot.md",
        "scripts/recovery.py": ROOT / "scripts" / "recovery.py",
        "nginx.conf": ROOT / "deploy" / "nginx.conf",
        "config/application.example.properties": ROOT / "deploy" / "application.example.properties",
        "LICENSE": ROOT / "LICENSE",
        "LICENSE-Soybean-Admin": WEB / "LICENSE",
    }
    for service in SERVICES:
        jars = sorted((ROOT / "eams-modules" / service / "target").glob(f"{service}-*-exec.jar"))
        if len(jars) != 1:
            raise ValueError(f"{service} 应只有一个可运行的 JAR，请核对该模块的 target 目录")
        files[f"services/{service}.jar"] = jars[0]

    migrations = sorted((ROOT / "db" / "migrations").glob("[0-9][0-9][0-9]_*.sql"))
    if not migrations or any(path.name.split("_")[0] != f"{i:03d}" for i, path in enumerate(migrations)):
        raise ValueError("数据库迁移必须从 000 开始连续编号")
    files.update({f"db/migrations/{path.name}": path for path in migrations})

    index = web_output / "index.html"
    assets = web_output / "assets"
    if not index.is_file() or not any(assets.glob("*.js")):
        raise ValueError("前端构建产物缺少 index.html 或 JS 文件")
    files["web/index.html"] = index
    # 项目只从 public 发布 favicon；本地额外文件不应随部署包发出。
    files["web/favicon.svg"] = web_output / "favicon.svg"
    static_types = {".css", ".js", ".mjs", ".json", ".svg", ".png", ".jpg", ".jpeg", ".webp", ".ico", ".woff", ".woff2"}
    for path in sorted(assets.rglob("*")):
        if path.is_file() and not path.is_symlink() and path.suffix.lower() in static_types:
            files[f"web/{path.relative_to(web_output).as_posix()}"] = path
    return files


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--maven", default="mvn", help="Maven 命令，或 mvn/mvn.cmd 的完整路径")
    parser.add_argument("--pnpm", default="pnpm", help="pnpm 命令，或 pnpm/pnpm.cmd 的完整路径")
    args = parser.parse_args()
    maven = shutil.which(args.maven)
    pnpm = shutil.which(args.pnpm)
    if not maven or not pnpm:
        parser.exit(1, "找不到 Maven 或 pnpm，请检查 PATH 或显式指定命令路径。\n")

    try:
        OUTPUT_DIR.mkdir(parents=True, exist_ok=True)
        with tempfile.TemporaryDirectory(prefix="build-", dir=OUTPUT_DIR) as temporary:
            web_output = Path(temporary) / "web"
            build(maven, pnpm, web_output)
            files = release_files(web_output)
            temporary_zip = web_output.parent / ARCHIVE_NAME
            with ZipFile(temporary_zip, "x", compression=ZIP_DEFLATED, compresslevel=3) as archive:
                for name, path in sorted(files.items()):
                    archive.write(path, name)
            # 两个构建都成功后再替换成品，失败时保留上一次的包。
            destination = OUTPUT_DIR / ARCHIVE_NAME
            temporary_zip.replace(destination)
        print(f"部署包已生成：{destination}")
    except (OSError, ValueError, subprocess.CalledProcessError) as error:
        parser.exit(1, f"打包失败：{error}\n")


if __name__ == "__main__":
    main()

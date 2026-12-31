#!/usr/bin/env python3
"""备份或恢复课作间的 MySQL 数据和课节视频。"""

import argparse
import hashlib
import json
import re
import shutil
import subprocess
import sys
from datetime import datetime, timezone
from pathlib import Path


REPO = Path(__file__).resolve().parents[1]
VERSION = 1
DB_NAME = re.compile(r"[A-Za-z0-9_]{1,64}")
VIDEO_KEY = re.compile(r"[0-9a-f]{8}(?:-[0-9a-f]{4}){3}-[0-9a-f]{12}")
SHA256 = re.compile(r"[0-9a-f]{64}")
SYSTEM_DATABASES = {"mysql", "sys", "information_schema", "performance_schema"}


class RecoveryError(Exception):
    pass


def database_name(text):
    if not isinstance(text, str) or not DB_NAME.fullmatch(text) or text.lower() in SYSTEM_DATABASES:
        raise RecoveryError("数据库名须为 1 到 64 个字母、数字或下划线，且不能使用系统库。")
    return text


def new_directory(path):
    if path.exists() or path.is_symlink():
        raise RecoveryError(f"目标目录已存在，请指定一个新目录：{path}")
    directory = path.resolve()
    if directory.is_relative_to(REPO):
        raise RecoveryError("请在项目仓库之外保存备份或恢复视频。")
    if not directory.parent.is_dir():
        raise RecoveryError(f"请先创建父目录：{directory.parent}")
    return directory


def checked_file(directory, name):
    file = directory / name
    if file.is_symlink() or not file.is_file() or file.resolve().parent != directory:
        raise RecoveryError(f"缺少文件或文件位置无效：{file}")
    return file


def sha256(path):
    with path.open("rb") as stream:
        return hashlib.file_digest(stream, "sha256").hexdigest()


def copy_video(source, destination, expected=None):
    with source.open("rb") as reader, destination.open("xb") as writer:
        shutil.copyfileobj(reader, writer, length=1024 * 1024)
    digest = sha256(destination)
    if expected is not None and digest != expected:
        raise RecoveryError(f"复制后视频校验失败：{destination.name}")
    return digest


def mysql_options(args):
    if args.mysql_option_file:
        file = args.mysql_option_file.resolve(strict=True)
        return [f"--defaults-file={file}"]
    return ["--no-defaults", f"--login-path={args.login_path}"]


def mysql_output(options, database, statement):
    return subprocess.check_output([
        "mysql", *options, "--default-character-set=utf8mb4", "--batch", "--skip-column-names",
        f"--database={database}", f"--execute={statement}",
    ], encoding="utf-8")


def video_keys(options, database):
    result = mysql_output(options, database,
                          "SELECT DISTINCT video_key FROM edu_course_lesson WHERE video_key IS NOT NULL")
    keys = sorted(result.splitlines())
    if any(not VIDEO_KEY.fullmatch(key) for key in keys):
        raise RecoveryError("数据库里有无法识别的视频标识，备份或恢复已停止。")
    return keys


def backup(args):
    database = database_name(args.database)
    options = mysql_options(args)
    destination = new_directory(args.snapshot)
    source_videos = args.videos.resolve()
    if destination.is_relative_to(source_videos) or source_videos.is_relative_to(destination):
        raise RecoveryError("备份目录和在用的视频目录不能相互包含。")
    # 先检查每一条关联都能找到原视频，再导出数据库。
    keys = video_keys(options, database)
    sources = {key: checked_file(source_videos, f"{key}.mp4") for key in keys}

    destination.mkdir(mode=0o700)
    video_directory = destination / "videos"
    video_directory.mkdir()
    dump = destination / "database.sql"
    subprocess.run([
        "mysqldump", *options, "--default-character-set=utf8mb4", "--single-transaction",
        "--set-gtid-purged=OFF", "--no-tablespaces", "--skip-lock-tables", "--skip-add-locks",
        "--skip-add-drop-table", "--skip-disable-keys", "--skip-triggers", "--hex-blob",
        f"--result-file={dump}", database,
    ], check=True)
    hashes = {key: copy_video(file, video_directory / file.name) for key, file in sources.items()}
    manifest = {
        "version": VERSION,
        "createdAt": datetime.now(timezone.utc).isoformat(),
        "sourceDatabase": database,
        "databaseSha256": sha256(dump),
        "videos": hashes,
    }
    # 清单最后写入；中断后只留下未完成的目录，校验命令不会把它当作完整备份。
    with (destination / "manifest.json").open("x", encoding="utf-8") as file:
        json.dump(manifest, file, ensure_ascii=False, indent=2)
        file.write("\n")
    print(f"已备份数据库和 {len(hashes)} 个视频：{destination}")


def verify_snapshot(directory):
    directory = directory.resolve(strict=True)
    manifest = json.loads(checked_file(directory, "manifest.json").read_text(encoding="utf-8"))
    if not isinstance(manifest, dict) or manifest.get("version") != VERSION:
        raise RecoveryError("备份清单版本无法识别。")
    source = database_name(manifest.get("sourceDatabase"))
    sql_hash = manifest.get("databaseSha256")
    hashes = manifest.get("videos")
    if (not isinstance(sql_hash, str) or not SHA256.fullmatch(sql_hash)
            or not isinstance(hashes, dict)
            or any(not VIDEO_KEY.fullmatch(key) or not isinstance(digest, str) or not SHA256.fullmatch(digest)
                   for key, digest in hashes.items())):
        raise RecoveryError("备份清单中的文件标识或校验值无效。")

    dump = checked_file(directory, "database.sql")
    if sha256(dump) != sql_hash:
        raise RecoveryError("database.sql 校验失败，请找回完整的备份。")
    video_directory = directory / "videos"
    if not video_directory.is_dir() or video_directory.resolve() != video_directory:
        raise RecoveryError("备份的视频目录缺失或指向外部位置。")
    videos = {}
    for key, digest in hashes.items():
        file = checked_file(video_directory, f"{key}.mp4")
        if sha256(file) != digest:
            raise RecoveryError(f"视频校验失败：{file.name}")
        videos[key] = file
    return source, dump, videos, hashes


def verify(args):
    source, _, videos, _ = verify_snapshot(args.snapshot)
    print(f"校验通过：数据库 {source}，{len(videos)} 个视频。")


def restore(args):
    database = database_name(args.database)
    source, dump, videos, hashes = verify_snapshot(args.snapshot)
    if database.lower() == source.lower():
        raise RecoveryError("请恢复到一个不同名的空数据库，不能覆盖原库。")

    options = mysql_options(args)
    destination = new_directory(args.videos)
    if destination.is_relative_to(args.snapshot.resolve()):
        raise RecoveryError("恢复的视频目录不能设在备份目录里面。")
    count = mysql_output(options, database,
                         "SELECT COUNT(*) FROM information_schema.tables WHERE table_schema = DATABASE()").strip()
    if count != "0":
        raise RecoveryError("恢复目标数据库已有表，请创建另一个空数据库。")

    destination.mkdir(mode=0o700)
    for key, file in videos.items():
        copy_video(file, destination / file.name, hashes[key])
    with dump.open("rb") as stream:
        subprocess.run([
            "mysql", *options, "--default-character-set=utf8mb4", "--binary-mode", "--batch",
            f"--database={database}",
        ], stdin=stream, check=True)

    if video_keys(options, database) != sorted(videos):
        raise RecoveryError("恢复后的课程与视频文件不匹配。不要切换应用，先检查备份。")
    print(f"已恢复到 {database}，共 {len(videos)} 个视频：{destination}")


def add_mysql_arguments(parser):
    parser.add_argument("--database", required=True, help="MySQL 数据库名")
    parser.add_argument("--videos", required=True, type=Path, help="课程视频目录")
    credentials = parser.add_mutually_exclusive_group(required=True)
    credentials.add_argument("--login-path", help="mysql_config_editor 保存的连接名")
    credentials.add_argument("--mysql-option-file", type=Path, help="仓库外的 MySQL 客户端配置文件")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    modes = parser.add_subparsers(dest="command", required=True)
    for handler, help_text in (
        (backup, "备份已停止写入的库和视频"),
        (verify, "校验备份文件"),
        (restore, "恢复到不同名的空数据库和新视频目录"),
    ):
        command = modes.add_parser(handler.__name__, help=help_text)
        command.add_argument("--snapshot", required=True, type=Path, help="备份目录")
        if handler is not verify:
            add_mysql_arguments(command)
        command.set_defaults(handler=handler)
    args = parser.parse_args()
    try:
        args.handler(args)
    except (RecoveryError, OSError, ValueError, subprocess.CalledProcessError) as error:
        print(f"操作未完成：{error}", file=sys.stderr)
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main())

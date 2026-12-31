import argparse
import base64
import os
from pathlib import Path
import secrets


def main():
    parser = argparse.ArgumentParser(description="生成课作间 Docker 部署的私有配置。")
    parser.add_argument("--directory", type=Path, default=Path(__file__).resolve().parent / "secrets")
    directory = parser.parse_args().directory
    if directory.is_symlink():
        parser.error("私有配置目录不能是符号链接。")
    directory.mkdir(mode=0o700, exist_ok=True)
    if os.name != "nt":
        directory.chmod(0o700)

    # 使用独占创建：重复运行保留原密码和 JWT 密钥。
    for name, value in {
        "mysql-root-password": secrets.token_hex(32),
        "db-password": secrets.token_hex(32),
        "jwt-secret": base64.b64encode(secrets.token_bytes(32)).decode("ascii"),
    }.items():
        path = directory / name
        try:
            with path.open("x", encoding="ascii") as target:
                target.write(value)
        except FileExistsError:
            if not path.is_file() or path.is_symlink():
                parser.error(f"私有配置文件位置无效：{path}")
            continue
        if os.name != "nt":
            # 主机用私有目录限制访问，容器内的应用用户可读单独挂载的文件。
            path.chmod(0o644)
    print(f"部署所需的私有配置已放在 {directory}。")


if __name__ == "__main__":
    main()

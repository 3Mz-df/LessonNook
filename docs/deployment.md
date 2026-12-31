# 课作间单机部署（源码）

想统一构建和启动服务，可以使用 [Docker 单机部署](docker.md)。本文适用于手动管理 Java、MySQL 和 Nginx 的环境。

在一台主机上运行系统服务、课程服务和 MySQL，由 Nginx 对外提供网页和 API。浏览器访问同一个站点就能登录、上传和播放视频。这个部署方式无需启动 Nacos、网关或 Vite 开发服务器。

## 从 GitHub 拉取源码并构建

在服务器准备 Git、JDK 17、Maven、MySQL 8 和 Nginx；前端所需的 Node.js、pnpm 版本见 [`eams-web/package.json`](../eams-web/package.json) 的 `engines` 和 `packageManager`。用 `mvn -v` 确认 Maven 使用 JDK 17。

在 GitHub 仓库页面点击「Code → HTTPS」，复制地址后填进下面的命令。上线时可在克隆后用 `git switch --detach <标签或提交>` 切到已验收的版本，并用 `git rev-parse --short HEAD` 记录本次部署的版本。

```sh
git clone "<复制的仓库地址>" kezuojian
cd kezuojian
mvn -pl "eams-modules/eams-system,eams-modules/eams-course" -am package
cd eams-web
pnpm install --frozen-lockfile
pnpm build --outDir ../target/site/web
cd ..
```

生产前端使用仓库中的 `.env.prod`，系统和课程服务分别走同站的 `/api/system` 和 `/api/course`。保持这两个前缀与 Nginx 配置一致，播放请求才能携带登录后获得的播放 Cookie。

把运行所需文件整理到 `target/site/`。下文把这个目录称为**运行目录**。

Linux：

```sh
mkdir -p target/site/services
cp deploy/nginx.conf target/site/nginx.conf
cp eams-modules/eams-system/target/eams-system-1.0.0-SNAPSHOT-exec.jar target/site/services/eams-system.jar
cp eams-modules/eams-course/target/eams-course-1.0.0-SNAPSHOT-exec.jar target/site/services/eams-course.jar
```

Windows PowerShell：

```powershell
New-Item -ItemType Directory -Force -Path target/site/services | Out-Null
Copy-Item -LiteralPath deploy/nginx.conf -Destination target/site/nginx.conf
Copy-Item -LiteralPath eams-modules/eams-system/target/eams-system-1.0.0-SNAPSHOT-exec.jar -Destination target/site/services/eams-system.jar
Copy-Item -LiteralPath eams-modules/eams-course/target/eams-course-1.0.0-SNAPSHOT-exec.jar -Destination target/site/services/eams-course.jar
```

此时运行目录应包含 `web/index.html`、`web/assets/`、`services/eams-system.jar`、`services/eams-course.jar` 和 `nginx.conf`。构建产物在 Git 忽略的 `target/` 里，由服务器生成。

如果手里已有 `kezuojian-single-host.zip`，可直接解压并跳过上述构建步骤。解压目录就是运行目录，下面的数据库初始化、私有配置和启动步骤仍要完成。

## 初始化或升级数据库

在**仓库根目录**打开终端；使用 ZIP 时在**解压目录**打开终端。这样 MySQL 客户端里的 `SOURCE` 命令才能找到 `db/migrations/`。连接本机 MySQL：`mysql -h 127.0.0.1 -u root -p --default-character-set=utf8mb4`。

首次部署到空库时，将 `YOUR_DB_PASSWORD` 换成新建应用账号的密码，在 MySQL 客户端依次执行：

```sql
CREATE DATABASE eams CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
USE eams;
SOURCE db/migrations/000_create_base_tables.sql;
SOURCE db/migrations/001_create_course_lesson.sql;
SOURCE db/migrations/002_add_lesson_video.sql;
SOURCE db/migrations/003_add_platform_roles_and_content_owners.sql;
SOURCE db/migrations/004_add_creator_applications.sql;
SOURCE db/migrations/005_add_course_learning.sql;
SOURCE db/migrations/006_add_course_moderation.sql;
SOURCE db/migrations/007_add_public_course_details.sql;

CREATE USER 'eams_app'@'127.0.0.1' IDENTIFIED BY 'YOUR_DB_PASSWORD';
GRANT SELECT, INSERT, UPDATE, DELETE ON eams.* TO 'eams_app'@'127.0.0.1';
```

已有库请先[备份](recovery.md)，再核对实际表结构，按编号只执行缺失的迁移。例如已经执行到 `006` 的库，只补 `007`，无需重建库或应用账号。已有完整备份可恢复到另一套空库后先验证。空库脚本只建表，没有预置课程、用户或默认管理员密码。

## 填写私有配置

源码部署用仓库里的 `deploy/application.example.properties` 作模板；ZIP 中的模板位于 `config/application.example.properties`。复制到仓库及运行目录之外，例如 Linux 的 `/etc/kezuojian/application.properties` 或 Windows 的 `C:/kezuojian-private/application.properties`，只给运行 Java 的账号及运维人员读取权限。两个服务读取同一份文件：

- `EAMS_DB_URL`、`EAMS_DB_USER`、`EAMS_DB_PASSWORD` 指向已准备好的业务库和应用账号。按 `.properties` 格式填写，密码含反斜杠时每个 `\` 写成 `\\`。
- `eams.jwt.secret` 填一个新的 Base64 密钥，可在有 OpenSSL 的可信终端运行 `openssl rand -base64 32` 生成。两项服务必须使用同一个值。
- `EAMS_COURSE_VIDEO_DIR` 填运行目录之外的持久目录绝对路径，例如 `/srv/kezuojian-data/videos`。先创建目录并让运行课程服务的账号能写入。Windows 配置使用 `C:/kezuojian-data/videos` 这样的路径。

实际密码、密钥、业务数据库和视频保存在服务器的私有位置。Git 仓库里只保留模板、迁移和部署说明。

## 启动两个服务和 Nginx

从运行目录打开两个终端，分别运行。Windows 把配置路径替换为自己的 `file:C:/kezuojian-private/application.properties`。

```sh
java -jar services/eams-system.jar "--spring.config.additional-location=file:/etc/kezuojian/application.properties"
```

```sh
java -jar services/eams-course.jar "--spring.config.additional-location=file:/etc/kezuojian/application.properties"
```

系统服务监听 `127.0.0.1:8084`，课程服务监听 `127.0.0.1:8085`。持续运行时，可交给操作系统的服务管理器，并设置自动重启。

Nginx 用运行目录作为前缀。默认网站只监听本机 `127.0.0.1:8080`。先创建日志目录并检查配置，成功后启动。

Linux：

```sh
mkdir -p logs
nginx -p "$PWD/" -c nginx.conf -t
nginx -p "$PWD/" -c nginx.conf
```

Windows PowerShell（把 Nginx 可执行文件路径改成实际路径）：

```powershell
New-Item -ItemType Directory -Force logs | Out-Null
$prefix = (Get-Location).Path.Replace('\', '/') + '/'
& 'C:/nginx/nginx.exe' -p $prefix -c nginx.conf -t
& 'C:/nginx/nginx.exe' -p $prefix -c nginx.conf
```

在部署主机上打开 [课作间登录页](http://127.0.0.1:8080/login)。停止 Nginx 时用相同的 `-p`、`-c` 参数加上 `-s quit`。如果后端端口改了，要把 `nginx.conf` 对应的 `proxy_pass` 一起改。`/api/system/system/user/login` 会转发到系统服务的 `/system/user/login`，课程接口同理。视频支持拖动，上传单个 MP4 的上限是 200 MB。

## 开通管理员并验收

1. 在登录页通过「用户注册」创建运营账号，用数据库管理账号将对应启用用户设为管理员。先查询确认 ID 和用户名，再把下面的条件替换为真实值。

   ```sql
   UPDATE sys_user
   SET platform_role = 'ADMIN'
   WHERE id = 1 AND username = 'admin' AND status = 1;
   ```

2. 从「管理员登录」验证账号。另注册一个学员，完成创作者申请、审核、发课、上传视频和上架。用访客窗口打开已上架套餐，确认试看可播放。
3. 用学员账号领取免费课，播放、拖动并暂停，刷新「我的课程」或重新登录，确认能恢复观看位置。临时测试数据请建在与正式业务分开的库中。完整流程见[试用指南](pilot.md)。

## 更换版本和对外提供访问

1. 从 GitHub 拉取要更新的版本，在新目录提前构建和整理运行文件。把现有域名、TLS 证书路径和端口设置迁到新 Nginx 配置中，并保留旧运行目录、私有配置与视频目录。
2. 切换前停止旧的 Java 服务，暂停写入并[备份数据库与视频](recovery.md)。按编号应用缺失的迁移，停止旧 Nginx，再用同一份私有配置启动新的 Java 服务和 Nginx。
3. 在开放访问前验证登录、试看、领取和续播。若新版本已升级数据库，需要回退时同时考虑数据库结构和数据；不要只把程序换回旧版。

给其他用户使用时，先准备域名和有效的 TLS 证书。将 `nginx.conf` 中的 `listen` 和 `server_name` 改为 `listen 443 ssl;` 和实际域名，并设置 `ssl_certificate`、`ssl_certificate_key`。保留 Nginx 的协议转发配置，使 HTTPS 下的播放 Cookie 带上 `Secure`。防火墙只开放对外网站需要的端口，MySQL 和两个 Java 服务留在主机内部。

## 可选：生成 ZIP 部署包

如果需要给另一台机器提供已构建的运行文件，在仓库根目录准备 Python 3.11 或更新版本，并运行 `python scripts/package_release.py`。产物为 `target/release/kezuojian-single-host.zip`。Maven 不在 PATH 时，可用 `--maven` 指定 `mvn` 或 `mvn.cmd` 的完整路径。接收 ZIP 的机器无需安装 Maven、Node.js 或 pnpm；仍需 Java 17、MySQL 8 和 Nginx。备份工具另需 Python 和 MySQL 客户端。

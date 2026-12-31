# Docker 单机部署

Docker 会把网页、两个 Java 服务和 MySQL 一起启动。空库会自动执行 `db/migrations/` 中的 SQL，课程视频和数据库分别保存在独立的数据卷。当前 Compose 可以从源码构建；预构建镜像须等对应的 `v*` 标签通过验证并发布后才能拉取。

## 第一次启动

安装 Docker 和 Compose v2 或更新版本。以下命令在仓库根目录运行。用 Python 3.11 或更新版本生成一次私有配置（如果命令是 `python3`，就用 `python3`）。也可以在另一台机器生成 `deploy/secrets/` 后私下复制过来；服务器运行应用不依赖 Python。升级时保留这三个文件。

```sh
python deploy/init-docker.py
docker compose -f deploy/compose.yaml up -d --build --wait --wait-timeout 240
```

在部署主机打开 [登录页](http://127.0.0.1:18080/login)。需要改端口或选择镜像版本时，再把 `deploy/docker.env.example` 复制为 `deploy/.env` 并修改；已有该文件时直接编辑。使用 `docker compose -f deploy/compose.yaml ps -a` 查看状态。`migrate` 任务显示 `Exited (0)` 表示它正常完成了，网页、系统、课程和数据库会继续运行。失败时用 `docker compose -f deploy/compose.yaml logs migrate` 检查具体原因。

有正式发布的镜像后，把 `deploy/.env` 中的 `COURSECREATION_VERSION` 改成该发布的实际标签，然后执行：

```sh
docker compose -f deploy/compose.yaml pull
docker compose -f deploy/compose.yaml up -d --no-build --wait --wait-timeout 240
```

这样服务器不必安装 Java、Maven、Node.js、pnpm 或单独安装 MySQL。正式镜像先以 Linux x86_64 为验证目标。启动后仍应走一遍[试用流程](pilot.md)。用 `docker compose -f deploy/compose.yaml down` 停止站点，保留数据卷；不要加 `--volumes`，它会删除数据库和视频卷。

## 首位管理员

登录页没有预置账号。先从「用户注册」创建运营账号，再从部署主机执行以下命令进入容器内的 MySQL。连接使用 Docker 已挂载的数据库管理员配置，不需要把密码打在终端命令里。

```sh
docker compose -f deploy/compose.yaml exec db sh -c 'export MYSQL_PWD="$(cat /run/secrets/mysql_root_password)"; exec mysql -uroot eams'
```

将下面的 `my_admin` 改为实际用户名；先确认查询结果，再提升这一位已启用的用户。

```sql
SELECT id, username, status, platform_role FROM sys_user WHERE username = 'my_admin';
UPDATE sys_user SET platform_role = 'ADMIN' WHERE username = 'my_admin' AND status = 1;
EXIT;
```

随后用原密码从「管理员登录」进入。

## 备份与升级

升级时保留原来的 Compose 项目名、`deploy/.env`、`deploy/secrets/` 和两个数据卷。先停止网页和两个后端，保持 `db` 运行：

```sh
docker compose -f deploy/compose.yaml stop web system course
```

下面是 Linux 上导出数据库、复制视频的例子。把 `/srv/kezuojian-backups` 换成仓库外的备份位置，完成后把整个备份复制到独立存储。

```sh
umask 077
snapshot="/srv/kezuojian-backups/$(date +%Y%m%d-%H%M%S)"
mkdir -p "$snapshot/videos"
docker compose -f deploy/compose.yaml exec -T db sh -c 'export MYSQL_PWD="$(cat /run/secrets/mysql_root_password)"; exec mysqldump -uroot --single-transaction --no-tablespaces --set-gtid-purged=OFF --skip-add-drop-table eams' > "$snapshot/database.sql"
docker compose -f deploy/compose.yaml cp course:/app/data/videos/. "$snapshot/videos/"
```

另存对应的标签、部署配置和私有文件，并在另一套环境验证备份。完成备份后，切换到新标签对应的部署配置，将 `deploy/.env` 的 `COURSECREATION_VERSION` 改为新标签，再执行：

```sh
docker compose -f deploy/compose.yaml pull
docker compose -f deploy/compose.yaml up -d --no-build --wait --wait-timeout 240
```

`migrate` 先检查已经执行的 SQL，只补尚未登记的迁移，成功后才启动 Java 服务。历史脚本被修改、迁移中断、或镜像比数据库版本旧时，任务会停止。不要删除迁移记录来重试；先查日志并核对备份。需要退回旧版时，要一起恢复升级前的数据库和视频。

现有[备份与恢复脚本](recovery.md)仍可用于手工部署。源码模式的库和视频不会自动迁入 Docker。不要挂载原 MySQL 的物理目录；如果已有业务数据，先保留原部署，在单独环境进行逻辑迁移和验收。容器发现库里已有业务表却没有迁移记录时会停止，避免重复改表。

## 对外访问

默认只监听宿主机的 `127.0.0.1:18080`。在服务器上配置域名和 HTTPS 反向代理，将请求转到这个端口；要让播放凭据按 HTTPS 签发，在 `deploy/.env` 设置 `COURSECREATION_PUBLIC_SCHEME=https` 并重建网页容器。MySQL 和 Java 服务均留在容器内网。对外开放前，请用手机或其他外网设备验收登录、上传、试看、领课和续播。

## 项目维护者

`python scripts/verify-docker.py` 会在独立 Compose 项目验证空库安装和升级，覆盖上传、Range 试看、播放凭据及历史数据保留。GitHub Actions 会先跑这套验证，通过后只在推送 `v*` 标签时发布同版本的四个镜像到 GHCR；第一次发布后，检查四个包的可见性是否为公开。

IDEA + `pnpm dev` 的[本地开发](development.md)依然可用。不使用 Docker 时，继续参考[源码部署](deployment.md)。

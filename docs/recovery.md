# 备份与恢复

课作间的课程、套餐、账号和学习进度在 MySQL 中，视频保存在课程服务的文件目录。备份需要同时保存这两部分。脚本会备份数据库中有记录的视频，避免把视频目录里的其他文件一起打包。

准备 Python 3.11 或更新版本，以及与服务器匹配的 MySQL 客户端。确认终端能直接运行 `mysql`、`mysqldump` 和 `mysql_config_editor`。Windows 上如果使用 Python Launcher，可把下面的 `python` 换成 `py -3`。以下命令都在仓库根目录或部署包解压目录运行，目录和数据库名按实际环境替换。

## 备份当前环境

1. 请数据库管理员准备一个可读取整个业务库的备份账号。用下列命令保存连接，按提示输入密码。`--user` 和 `--host` 填写实际连接信息。

   ```sh
   mysql_config_editor set --login-path=kz-backup --host=127.0.0.1 --user=kz_backup --password
   ```

2. 等正在进行的上传结束，停止系统服务和课程服务，暂停其他对该库及视频目录的写入。备份成功后即可恢复服务。因为视频文件独立于 MySQL，备份期间上传、换片或删课节可能让数据库和文件对不上。

3. 把 `../course-videos` 改成课程服务实际使用的 `EAMS_COURSE_VIDEO_DIR`（默认是用户目录下的 `.eams/course-videos`）。`../kz-backup-01` 是仓库外尚未创建的备份目录。

   ```sh
   python scripts/recovery.py backup --database eams --videos ../course-videos --snapshot ../kz-backup-01 --login-path kz-backup
   python scripts/recovery.py verify --snapshot ../kz-backup-01
   ```

完整备份包含 `database.sql`、`videos/` 和 `manifest.json`。清单用于检查数据库导出和视频是否完整；缺少清单或校验失败时，请用新目录重新备份。请私下保存整份备份，里面有用户资料和密码哈希。备份不包含 MySQL 账号和权限、应用配置或 JWT 密钥；把部署配置和当前项目版本另行记录在私有位置。脚本导出当前应用的表和数据，安装者自行添加的触发器、存储过程和事件需另行备份。

## 恢复到独立环境

1. 在 MySQL 内新建一个与原库不同名的空库。给恢复账号授予这个库的建表和写入权限，避免使用有权限改动原库的账号。例如目标库叫 `eams_recovery`：

   ```sql
   CREATE DATABASE eams_recovery CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
   ```

2. 用 `mysql_config_editor` 另存连接 `kz-restore`，确认应用还没连到目标库。恢复可信的、由自己生成的备份，目标视频目录也必须是新目录。

   ```sh
   mysql_config_editor set --login-path=kz-restore --host=127.0.0.1 --user=kz_restore --password
   python scripts/recovery.py restore --snapshot ../kz-backup-01 --database eams_recovery --videos ../kz-recovered-videos --login-path kz-restore
   ```

   已有私有 MySQL 客户端配置文件时，可以用 `--mysql-option-file` 指定包含 `[client]` 配置的文件，代替 `--login-path`。

3. 恢复完成后，先用单独的服务实例验收。让系统和课程服务的 `EAMS_DB_URL` 指向恢复库，为应用账号配置访问权限；把课程服务的 `EAMS_COURSE_VIDEO_DIR` 设为恢复后的目录绝对路径。数据库已经包含备份时的表结构。先使用备份对应的应用版本，升级时再执行缺少的迁移。

4. 验收时打开一个已上架套餐，播放原来的试看视频；以已领课学员登录，确认「我的课程」能显示原有课节、进度并续播。确认没问题后，再考虑将正常服务切换到恢复库和视频目录。恢复中断时，保留原库和备份，用另一个空库和新目录重试。

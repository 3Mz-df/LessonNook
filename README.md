# 课作间 · 创作者授课平台

课作间面向希望分享技能和经验的个人创作者，由平台运营者统一部署和维护。当前版本支持学员自助注册、创作者申请审核、课程及课包上架、免费领课和学习续播。创作者可在网页里管理课节、上传视频和设置试看，访客可在套餐页播放开放的课节。

Kezuojian is an online learning platform where independent creators publish their courses and teach their audiences.

技术栈包括 Java 17、Spring Boot 3、Spring Cloud Alibaba、Nacos、MySQL、MyBatis-Plus、JWT 和 Vue 3。




## 平台角色与使用方式

- **平台管理员**从「管理员登录」进入管理后台，审核创作者申请、管理账号，也可对课程执行平台下架和解除发布限制。
- **学员**自行注册后从「用户登录」进入个人中心，浏览课程套餐、免费领课、从「我的课程」继续学习，也可提交创作者申请。
- **创作者**使用原账号从「用户登录」进入。通过审核后，在个人中心点击「刷新状态」就能进入创作者工作台，发布并管理自己的课程和课包。

## 发布验收

- **自助注册与审核**。用一位新用户完成注册、学员登录、申请、驳回后重申、管理员批准及发布自己的课程。待审和驳回时后端拒绝发课请求。
- **同站发课与归属校验**。两位创作者登录同一个站点。一位创作者上传三节课并把首节设为试看，另一位创作者也能独立发课。用双方账号验证各自只能管理自己的课程、课包、课节和视频，后端拒绝跨账号修改与关联。
- **学员完整学习流程**。学员登录后领取已上架的零元课包内的课程，在「我的课程」播放正片。拖动、暂停后退出并重新登录，检查是否定位到上次的课节和播放位置。用另一账号确认未领取时无法播放正片。
- **运营与恢复**。管理员下架课程并填写原因后，原试看和正片不可播放，创作者不能自行重新上架。管理员解除限制后，课程仍为下架，由创作者决定是否重新上架。执行迁移后核对原有课程、课包及关联数据。用[备份与恢复工具](docs/recovery.md)在独立环境恢复数据，确认课程记录、视频和学习进度都可访问。




## 单机部署

在独立主机上运行课作间，请从 GitHub 拉取源码，再按[单机部署指南](docs/deployment.md)构建前后端、初始化或升级 MySQL，并通过 Nginx 提供同一个站点。也可选用预先构建的 ZIP 部署包。下面的从空库启动步骤适用于本地开发；发课到领课的完整演练见[试用指南](docs/pilot.md)。


## 从空库启动

准备 JDK 17、Maven、MySQL 8、Node.js 和 pnpm。前端所需的 Node.js 与 pnpm 版本见 `eams-web/package.json` 的 `engines`。

1. 在仓库根目录运行 `mysql -h 127.0.0.1 -u root -p --default-character-set=utf8mb4`。在 MySQL 客户端执行以下语句，把 `YOUR_DB_PASSWORD` 换成你为应用账号设置的独立密码。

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

   CREATE USER 'eams_app'@'127.0.0.1' IDENTIFIED BY 'YOUR_DB_PASSWORD';
   GRANT SELECT, INSERT, UPDATE, DELETE ON eams.* TO 'eams_app'@'127.0.0.1';
   ```

   已有库请核对表结构，再按顺序应用尚未执行的迁移。新库初始化只建表，首位平台管理员在注册后开通。

2. 给系统服务和课程服务设置相同的环境变量。

   | 环境变量 | 用途 |
   | --- | --- |
   | `EAMS_DB_USER` | 应用数据库用户名，例如 `eams_app` |
   | `EAMS_DB_PASSWORD` | 创建应用数据库用户时设置的密码 |
   | `EAMS_DB_URL` | 可选。默认连接本机 `127.0.0.1:3306` 的 `eams` 库 |
   | `EAMS_JWT_SECRET` | 两个服务共用的 JWT 签名密钥。使用 Base64 编码，解码后至少 32 字节，可用 `openssl rand -base64 32` 生成一次 |

   本地用 IDEA 开发时，也可以在用户目录下使用私有配置。`.eams/database.properties` 写入 `EAMS_DB_USER` 和 `EAMS_DB_PASSWORD`，需要覆盖库地址时加一行 `EAMS_DB_URL`。`.eams/jwt.properties` 写入 `eams.jwt.secret`。每项一行，格式为 `键=值`。凭据文件保存在仓库外。

3. 在仓库根目录打包后端。用两个终端分别启动系统服务和课程服务，确保它们读取第 2 步的配置。以下参数用于本机体验，前端直接转发请求到两个服务。

   ```sh
   mvn -pl "eams-modules/eams-system,eams-modules/eams-course" -am package
   ```

   ```sh
   java -jar eams-modules/eams-system/target/eams-system-1.0.0-SNAPSHOT-exec.jar --spring.cloud.nacos.discovery.enabled=false --spring.cloud.discovery.enabled=false --spring.cloud.service-registry.auto-registration.enabled=false
   ```

   ```sh
   java -jar eams-modules/eams-course/target/eams-course-1.0.0-SNAPSHOT-exec.jar --spring.cloud.nacos.discovery.enabled=false --spring.cloud.discovery.enabled=false --spring.cloud.service-registry.auto-registration.enabled=false
   ```

   在 IDEA 里可以分别运行 `EamsSystemApplication` 和 `EamsCourseApplication`，并使用相同的启动参数。

4. 从仓库根目录启动前端，打开 [本地登录页](http://localhost:9527/login) 注册账号。

   ```sh
   cd eams-web
   pnpm install --frozen-lockfile
   pnpm dev
   ```

[系统服务接口文档](http://localhost:8084/doc.html) · [课程服务接口文档](http://localhost:8085/doc.html) · [学员端套餐目录](http://localhost:9527/shop)




## 首次开通管理员

先通过「用户注册」创建运营者的账号，再由有数据库管理权限的人在 `eams` 库执行以下 SQL。将示例中的账号 ID 和用户名替换为实际值，然后用原密码从「管理员登录」进入。

```sql
UPDATE sys_user
SET platform_role = 'ADMIN'
WHERE id = 1 AND username = 'admin' AND status = 1;
```

[本地登录页](http://localhost:9527/login)提供三个账号入口。管理员的接口登录地址是 `POST /system/user/admin-login`，学员和创作者使用 `POST /system/user/login`。学员提交申请后，管理员在「创作者审核」页审批。`GET /system/user/current` 返回账号当前的 `platformRole`。

已有课程或课包可用课程服务的 `PUT /content/owner` 分配给一位已启用的创作者，例如 `{"creatorId":5,"courseIds":[11],"packageIds":[21]}`。按实际 ID 填写。关联的课程和课包要一起选中，分配时保留课节和原有关联。




## 课节管理与公开试看

1. 创作者从「用户登录」进入，在「课程管理」选一门自己的课程，点「课节管理」。可以新增课节、调整播放顺序和设置「允许试看」。顺序相同的课节按创建的 ID 升序排列。
2. 在对应课节点「上传视频」，选择不超过 200 MB 的 MP4，再点「开始上传」。上传成功后可更换视频；删除课节会一并清除视频和该课节的学习进度。
3. 课程和包含它的套餐上架后，创作者在「课程套餐」点「分享」，复制公开链接或打开学员页。访客可在套餐内点「查看课节与试看」；课程已上架、视频已上传且允许试看时，课节才有「试看」按钮。领取后可在「我的课程」观看其余课节。

接口调用方式：

1. 在课程服务的 Knife4j 中授权创作者的登录令牌，找到「课节管理」。用 `POST /course/{courseId}/lessons` 创建课节，例如填写 `{"title":"认识光圈","sortOrder":1,"previewEnabled":true}`。保存接口返回课节 ID。顺序相同的课节按 ID 升序排列。
2. 用 `PUT /course/{courseId}/lessons/{lessonId}/video` 上传 MP4。请求类型是 `multipart/form-data`，文件字段名为 `file`。单个文件默认最大 200 MB，可以用环境变量 `EAMS_COURSE_VIDEO_DIR` 指定保存目录，默认是用户目录下的 `.eams/course-videos`。
3. 上架课程后，用 `GET /catalog/courses/{courseId}/lessons` 查看公开目录。标有 `previewAvailable: true` 的课节可以直接在浏览器打开 `http://localhost:8085/catalog/courses/{courseId}/lessons/{lessonId}/preview` 试看。关闭试看或下架课程后，试看地址返回 HTTP 404。




## 平台下架与整改

管理员在「课程管理」点「平台下架」并填写原因。课程会从公开目录移除，试看和正片停止播放，领取记录与学习进度保留。创作者可以在「详情」查看原因，并修改课程和课节；解除限制前不能重新上架或删除课程。管理员确认整改后点「解除限制」，课程仍是下架状态，由创作者自行重新上架。创作者主动下架的课程仍可以自行上架。

通过接口操作时，管理员调用 `PUT /course/{id}/offShelf`，请求体例如 `{"reason":"请补充视频素材来源"}`；创作者主动下架仍可不传请求体。管理员使用 `DELETE /course/{id}/moderation` 解除限制，这个接口只移除发布限制。


## 免费领课与继续学习

1. 用户登录，进入「课程套餐」，打开已上架的免费套餐，点课程旁的「免费领取」。同一账号对同一门课只保留一条领取记录。付费套餐暂未接入购买。
2. 从导航或个人中心进入「我的课程」。播放器会在观看期间定时保存进度，并在暂停、切换课节和离开页面时保存。重新登录后点「继续学习」，恢复上次观看的课节和播放位置。
3. 课程下架会停止提供正片，仍保留领取记录和进度。创作者也能用原账号领课学习；管理员账号只用于平台管理。

学习接口位于课程服务的 `/learning` 下：`PUT /packages/{packageId}/courses/{courseId}/enrollment` 领取，`GET /courses` 列出我的课程，`GET /courses/{courseId}` 返回课节及进度，`PUT /courses/{courseId}/lessons/{lessonId}/progress` 保存播放位置。浏览器使用 `POST /session` 获取播放 Cookie。部署时通过同一个站点反向代理课程服务（默认生产前缀 `/api/course`），让播放器能够携带 Cookie 请求正片。




## 备份与恢复

平台运营者可使用 [备份与恢复指南](docs/recovery.md)，将 MySQL 数据和课程视频一起备份、校验并恢复到另一套环境。




## 许可证

课作间使用 MIT 许可证。前端基于 Soybean Admin，沿用其 MIT 授权并保留原版权声明。[项目许可证](LICENSE) · [Soybean Admin 许可证](eams-web/LICENSE)

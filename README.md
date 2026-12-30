# 课作间 · 创作者授课平台

课作间面向希望分享技能和经验的个人创作者，由平台运营者统一部署和维护。当前版本支持学员自助注册、创作者申请审核、课程及课包上架。后端提供课节、视频上传和公开试看接口。

Kezuojian is an online learning platform where independent creators publish their courses and teach their audiences.

技术栈包括 Java 17、Spring Boot 3、Spring Cloud Alibaba、Nacos、MySQL、MyBatis-Plus、JWT 和 Vue 3。




## 平台角色与使用方式

- **平台管理员**从「管理员登录」进入管理后台，审核创作者申请，管理账号和下架课程。
- **学员**自行注册后从「用户登录」进入个人中心，浏览课程套餐并提交创作者申请。
- **创作者**使用原账号从「用户登录」进入。通过审核后，在个人中心点击「刷新状态」就能进入创作者工作台，发布并管理自己的课程和课包。

## 发布验收

- **自助注册与审核**。用一位新用户完成注册、学员登录、申请、驳回后重申、管理员批准及发布自己的课程。待审和驳回时后端拒绝发课请求。
- **同站发课与归属校验**。两位创作者登录同一个站点。一位创作者上传三节课并把首节设为试看，另一位创作者也能独立发课。用双方账号验证各自只能管理自己的课程、课包、课节和视频，后端拒绝跨账号修改与关联。
- **学员完整学习流程（计划）**。学员登录领课后能播放正片，重新登录后可以从上次的课节继续学习。正片播放需要已获得课程权限。
- **运营与恢复**。管理员可以审批创作者申请和下架课程，下架后公开链接停止提供试看。执行迁移后核对原有课程、课包及关联数据。验证从备份恢复后，课程记录和视频都可访问。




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




## 课节与试看接口

1. 在课程服务的 Knife4j 中授权创作者的登录令牌，找到「课节管理」。用 `POST /course/{courseId}/lessons` 创建课节，例如填写 `{"title":"认识光圈","sortOrder":1,"previewEnabled":true}`。保存接口返回课节 ID。顺序相同的课节按 ID 升序排列。
2. 用 `PUT /course/{courseId}/lessons/{lessonId}/video` 上传 MP4。请求类型是 `multipart/form-data`，文件字段名为 `file`。单个文件默认最大 200 MB，可以用环境变量 `EAMS_COURSE_VIDEO_DIR` 指定保存目录，默认是用户目录下的 `.eams/course-videos`。
3. 上架课程后，用 `GET /catalog/courses/{courseId}/lessons` 查看公开目录。标有 `previewAvailable: true` 的课节可以直接在浏览器打开 `http://localhost:8085/catalog/courses/{courseId}/lessons/{lessonId}/preview` 试看。关闭试看或下架课程后，试看地址返回 HTTP 404。




## 许可证

课作间使用 MIT 许可证。前端基于 Soybean Admin，沿用其 MIT 授权并保留原版权声明。[项目许可证](LICENSE) · [Soybean Admin 许可证](eams-web/LICENSE)

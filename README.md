<p align="center">
  <img src="docs/assets/readme/kezuojian-cover.jpg" alt="课作间 · 创作者授课平台" width="1100">
</p>

<p align="center">
  面向个人创作者的开源授课平台。创作者发布课程，学员可以免费领取并继续学习。
</p>

<p align="center">
  <a href="#产品预览">产品预览</a> ·
  <a href="docs/pilot.md">试用指南</a> ·
  <a href="docs/deployment.md">单机部署</a> ·
  <a href="docs/development.md">本地开发</a> ·
  <a href="LICENSE">MIT</a>
</p>

## 产品预览

**课程分享页** — 学员可以查看作者、学习目标与目录，打开试看，登录后领取免费课程。

[![课作间课程分享页：作者、学习目标、课节和试看入口](docs/assets/readme/course-preview.jpg)](docs/assets/readme/course-preview.jpg)

**创作者工作台** — 编辑课程、上传视频并私下预览；同一个工作区可以发布免费课、复制分享链接和查看课程数据。

[![课作间创作者工作台：从单门课程发布免费分享链接](docs/assets/readme/creator-workspace.jpg)](docs/assets/readme/creator-workspace.jpg)

## 核心功能

| 角色 | 可以做什么 |
| --- | --- |
| 学员 | 自助注册，浏览公开课程和套餐，试看和领取免费课程，查看完成进度并续播。 |
| 创作者 | 由学员申请并经审核后，用原账号发课。维护作者主页，发布自己的课程和课包，查看课程的领取和完课人数。 |
| 平台管理员 | 从独立入口登录，审核创作者申请、管理账号、下架课程和解除发布限制。 |

当前版本支持免费领课。平台下架课程后会停止播放，保留学员的领取记录和学习进度。

## 开始使用

- [本地开发](docs/development.md)：从空库启动、开通管理员、接口联调与发布验收。
- [单机部署](docs/deployment.md)：从 GitHub 拉取源码，在服务器构建前后端，配置 MySQL 和 Nginx。
- [试用指南](docs/pilot.md)：按创作者、学员和管理员的角色体验完整流程。
- [备份与恢复](docs/recovery.md)：一起备份和恢复 MySQL 数据与课程视频。

技术栈：Java 17、Spring Boot 3、Spring Cloud Alibaba、MyBatis-Plus、MySQL 8、Vue 3。

## 许可证

课作间使用 MIT 许可证。前端基于 Soybean Admin，沿用其 MIT 授权并保留原版权声明。[项目许可证](LICENSE) · [Soybean Admin 许可证](eams-web/LICENSE)

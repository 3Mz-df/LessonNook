<p align="center">
  <img src="docs/assets/readme/kezuojian-cover.jpg" alt="课作间：面向个人创作者的开源授课平台" width="1100">
</p>

<p align="center">
  <strong>面向个人创作者的开源授课平台</strong><br>
  创作者发布课程、分享链接；学员可以先试看，免费领取后继续学习。
</p>

<p align="center">
  <a href="#开始使用">快速开始</a> ·
  <a href="#产品预览">产品预览</a> ·
  <a href="docs/pilot.md">试用指南</a> ·
  <a href="#参与贡献">参与贡献</a>
</p>

## 产品预览

| 课程分享页 | 创作者工作台 |
| :---: | :---: |
| <a href="docs/assets/readme/course-preview.jpg"><img src="docs/assets/readme/course-preview.jpg" width="380" alt="课程分享页：课程介绍、学习目标和试看入口"></a> | <a href="docs/assets/readme/creator-workspace.jpg"><img src="docs/assets/readme/creator-workspace.jpg" width="380" alt="创作者工作台：编辑课节和发布免费课程"></a> |
| 浏览课程介绍和课节目录，可直接试看，登录后可领课。 | 上传视频、私下预览，发课后复制分享链接。 |

## 开始使用

推荐用 Docker 在本机试用。准备 Git、Docker（含 Compose v2）和 Python 3.11 或更高版本：

```sh
git clone https://github.com/3Mz-df/LessonNook.git
cd LessonNook
python deploy/init-docker.py
docker compose -f deploy/compose.yaml up -d --build --wait --wait-timeout 240
```

启动后打开 [本地登录页](http://127.0.0.1:18080/login)，按文档[开通首位管理员](docs/docker.md#首位管理员)，再按[试用指南](docs/pilot.md)体验从发课到续播的流程。

## 核心功能

| 角色 | 可以做什么 |
| --- | --- |
| 学员 | 自助注册，浏览公开课程和课包，试看、免费领课、查看学习进度并续播。 |
| 创作者 | 申请获批后用原账号发课，维护作者主页，管理自己的课程和课包，查看领取及完课人数。 |
| 平台管理员 | 从独立入口登录，审核创作者申请、管理账号、下架课程和解除发布限制。 |

当前支持免费领课。平台下架课程后会停止播放，保留学员的领取记录和学习进度。

## 项目文档

- [Docker 部署](docs/docker.md)：安装、升级和对外访问。
- [源码部署](docs/deployment.md)：不使用 Docker 时，手动构建前后端并配置 MySQL 和 Nginx。
- [本地开发](docs/development.md)：开发环境、接口联调与发布验收。
- [备份与恢复](docs/recovery.md)：一起备份和恢复 MySQL 数据与课程视频。

**技术栈：** Java 17、Spring Boot 3、Spring Cloud Alibaba、MyBatis-Plus、MySQL 8、Vue 3。

## 参与贡献

遇到问题或有改进建议，欢迎到 [GitHub Issues](https://github.com/3Mz-df/LessonNook/issues) 反馈。第一次参与贡献请先阅读[贡献指南](CONTRIBUTING.md)：里面说明如何选择 Issue、从 `main` 建立任务分支、按改动范围自测，以及怎样提交 PR。如果准备提 PR，可先按[本地开发文档](docs/development.md)验证改动，并在 PR 里写清楚自测结果。后续计划见[产品路线](docs/product-roadmap.md)。

## 许可证

课作间使用 MIT 许可证。前端基于 Soybean Admin，沿用其 MIT 授权并保留原版权声明。[项目许可证](LICENSE) · [Soybean Admin 许可证](eams-web/LICENSE)

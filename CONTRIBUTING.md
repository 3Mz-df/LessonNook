# 参与贡献

感谢你愿意改进课作间。本文说明第一次贡献时怎样找到合适的 Issue、怎样准备分支、怎样按改动范围自测，以及怎样提交 Pull Request。

## 1. 找到合适的 Issue

1. 先在 [GitHub Issues](https://github.com/3Mz-df/LessonNook/issues) 查看现有问题，优先选择描述清楚、范围明确、还没有人认领的 Issue。
2. 动手前在 Issue 下留言说明你打算怎么处理，避免和其他人做同一件事。
3. 如果准备做较大的改动或新功能，先开一个 Issue 说明背景和方案，确认方向后再写代码。
4. 只修改与当前 Issue 有关的内容；发现问题但不在本次范围内时，可以单独开 Issue 记录。

## 2. Fork 仓库并建立任务分支

1. 在 GitHub 上 fork [3Mz-df/LessonNook](https://github.com/3Mz-df/LessonNook)。
2. 克隆你自己的 fork，并把原仓库加为 `upstream`：

   ```sh
   git clone https://github.com/<你的用户名>/LessonNook.git
   cd LessonNook
   git remote add upstream https://github.com/3Mz-df/LessonNook.git
   ```

3. 每次开始新任务前，先从最新的 `main` 同步，再建立任务分支：

   ```sh
   git fetch upstream main
   git switch -c <任务分支名> upstream/main
   ```

   不要从旧的分支或旧的 `main` 拷贝改动。分支名建议带上用途，例如 `docs/first-contribution-guide`、`fix/lesson-upload-404`。

## 3. 按改动范围选择自测方式

准备环境和完整启动步骤见 [本地开发](docs/development.md)；只用 Docker 试用见 [Docker 部署](docs/docker.md)。请按你的改动范围选择自测方式，并在 PR 正文里记录结果。

### 只改文档

- 检查修改后的 Markdown 预览，确认标题层级、表格、代码块和图片正常。
- 逐个打开新增或修改的链接，确认能访问。
- 不需要启动数据库或服务。

### 后端改动（`eams-common`、`eams-modules`）

- 准备 JDK 17、Maven、MySQL 8，按 [本地开发](docs/development.md) 初始化空库并设置 `EAMS_DB_USER`、`EAMS_DB_PASSWORD`、`EAMS_JWT_SECRET` 等环境变量。
- 在根目录打包并启动相关服务：

  ```sh
  mvn -pl "eams-modules/eams-system,eams-modules/eams-course" -am package
  ```

- 运行与改动相关的后端测试；如果改了接口行为，按 [本地开发](docs/development.md) 的接口联调步骤验证，并在 PR 中写明调用的接口和结果。

### 前端改动（`eams-web`）

- 准备 Node.js 和 pnpm，版本见 `eams-web/package.json` 的 `engines`。
- 安装依赖并选择对应命令；具体脚本以 `eams-web/package.json` 的 `scripts` 为准：

  ```sh
  cd eams-web
  pnpm install --frozen-lockfile
  pnpm build
  ```

- 如果改动涉及页面交互，请按 [本地开发](docs/development.md) 启动前后端，说明你手动检查了哪些页面和操作。

### Docker 与部署脚本改动（`deploy/`、`scripts/`、`db/migrations/`）

- 按 [Docker 部署](docs/docker.md) 启动整套服务。
- 修改镜像构建、初始化或升级逻辑后，运行仓库的验证脚本：

  ```sh
  python scripts/verify-docker.py
  ```

- 涉及数据库迁移时，说明在空库和已有数据两种情况下分别检查了什么。

### 发布前验收

较大的功能或影响主流程的改动，请对照 [本机开发中的发布验收](docs/development.md#发布验收) 逐项检查注册与审核、发课与归属校验、学员学习流程、运营与恢复，并把完成情况写进 PR 正文。试玩完整流程可参考 [试用指南](docs/pilot.md)。

## 4. 提交 Pull Request

1. 把任务分支推送到你自己的 fork：

   ```sh
   git push origin <任务分支名>
   ```

2. 在 GitHub 上向原仓库提交 PR。PR 的目标分支是 **`3Mz-df/LessonNook` 的 `main`**，来源分支是你 fork 里的任务分支（页面会显示为 `<你的用户名>:<任务分支名>`）。
3. 在 PR 正文中写清：
   - 这个 PR 解决什么问题，关联哪个 Issue，例如 `Fixes #12` 或 `Closes #12`；
   - 改了哪些范围（文档、后端、前端、部署等）；
   - 执行了哪些自测命令、结果如何；没有运行的检查要说明原因；
   - 涉及界面变化时，附上前后对比或截图。
4. 一个 PR 尽量只处理一个 Issue；需要拆分的改动请分开提交。
5. 如果评审提出修改，请继续在同一个任务分支上提交并推送，PR 会自动更新。

## 相关文档

- [本地开发与接口联调](docs/development.md)
- [Docker 单机部署](docs/docker.md)
- [源码部署](docs/deployment.md)
- [试用指南](docs/pilot.md)
- [备份与恢复](docs/recovery.md)
- [产品路线](docs/product-roadmap.md)

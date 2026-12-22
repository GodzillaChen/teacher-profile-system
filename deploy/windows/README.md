# Windows 本地部署

在 Windows 10/11 上把本项目跑在 `http://localhost:5173` 的脚本与说明。适用于已克隆本仓库、想原生安装（不使用 Docker）的场景。

## 前置条件

- 管理员权限的 PowerShell（开始菜单搜索 PowerShell → 右键“以管理员身份运行”）
- 需要安装 **MySQL 8** 和 **Redis**，脚本不会静默安装这两个（涉及服务与密码设置），首次运行会检测并自动打开下载页
- JDK 17、Maven、Node.js 缺失时，脚本会尝试通过 winget 自动安装（没有 winget 则给出下载链接）

## 首次部署

1. 安装 MySQL 8：https://dev.mysql.com/downloads/installer/ ，选择 Server only，root 密码建议设为 `root`
2. 安装 Redis（二选一）
   - Memurai（推荐，会注册成 Windows 服务）：https://www.memurai.com/get-memurai
   - Redis for Windows：https://github.com/tporadowski/redis/releases ，解压后双击 `redis-server.exe`，窗口不要关
3. 在项目根目录执行：

```powershell
powershell -ExecutionPolicy Bypass -File .\deploy\windows\setup.ps1
```

脚本依次完成：检查/安装依赖 → 启动 MySQL、Redis → 初始化 `teacher_photo` 库（仅首次）→ `mvn package` 打包后端 → 启动后端 8080 → `npm install` 并启动前端 5173 → 打开浏览器。

数据库 root 密码不是 `root` 时：

```powershell
powershell -ExecutionPolicy Bypass -File .\deploy\windows\setup.ps1 -DbPassword "你的密码"
```

## 日常启动

```powershell
powershell -ExecutionPolicy Bypass -File .\deploy\windows\start.ps1
```

作用：确保 MySQL/Redis 在跑 → 后端未启动则启动 → 前端未启动则启动 → 打开浏览器。已安装的服务和已打包的 jar 不会重复处理。

密码不是 `root` 时加 `-DbPassword "你的密码"`。

## 访问与账号

- 地址：http://localhost:5173 （前端 5173，后端 8080，前端 `/api` 已代理到后端）

| 角色 | 工号 | 密码 |
| --- | --- | --- |
| 校级管理者 | `satc_cj7x3` | `Cjj6#Sc9!Hx` |
| 部门管理者 | `dept01` | `123456` |
| 青年教师 | `teacher01` | `123456` |

## 常见问题

| 现象 | 处理 |
| --- | --- |
| 登录提示系统繁忙/密码错误 | 确认 Redis 在运行：`redis-cli ping` 应返回 `PONG` |
| 后端窗口报 Access denied | `setup.ps1 -DbPassword "真实密码"` 重跑，或把 `backend/src/main/resources/application.yml` 的 `password` 改成真实密码 |
| 8080 / 5173 被占用 | `netstat -ano | findstr :8080` 查 PID，`taskkill /PID xxx /F`；或换端口启动 |
| 中文乱码 / 建库报字段超长 | 手工导入时务必加 `--default-character-set=utf8mb4` |
| 上传 PDF 报错 | 在 `backend` 目录下建 `uploads` 文件夹 |
| Maven 依赖下载慢 | 脚本首次运行会写入 `%USERPROFILE%\.m2\settings.xml` 使用阿里云镜像，已有该文件则不覆盖 |

## 说明

- 脚本只做环境检查、建库、打包、启动，不改动任何业务代码与配置；后端端口、数据库账号仍由 `backend/src/main/resources/application.yml` 决定。
- 需要完整业务数据（不止演示数据）时，按仓库根目录 `README.md` 的顺序手工执行 `backend/sql/import_*.sql`。

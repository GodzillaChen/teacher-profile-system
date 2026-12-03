# 青年教师数字画像评价系统

面向青年教师的数字画像与评价平台：教师填报个人数据、查看五维画像与成长趋势；部门管理者审核本部门数据并查看部门大盘；校级管理者查看全校看板、维护教师/账号/部门与评分口径。

## 技术栈

- 前端：Vue 3（`<script setup>`）+ Vite + Tailwind CSS + ECharts
- 后端：Spring Boot 3.2 + MyBatis-Plus + MySQL 8 + Redis（Spring Cache）+ Apache POI
- 鉴权：Redis 不透明 token（`Authorization: Bearer <token>`，下载链接支持 `?token=`）
- 角色：`teacher` 青年教师（本人数据）/ `dept` 部门管理者（本部门）/ `admin` 校级管理者（全校）

## 目录结构

```
T_test/
├─ src/                     前端源码
│  ├─ api/                  接口封装（axios）
│  ├─ components/           布局、弹窗、审核组件
│  ├─ views/                各角色页面
│  ├─ data/constants.js     菜单、下拉选项常量
│  └─ store.js              全局状态
├─ backend/
│  ├─ src/main/java/cn/skye17/teacherphoto/
│  │  ├─ controller/        接口层
│  │  ├─ service/           业务层（impl 为实现）
│  │  ├─ mapper/            数据访问层
│  │  ├─ entity/            表实体
│  │  ├─ support/           权限校验、评分计算等公共组件
│  │  └─ config/            拦截器、缓存、上传、评分口径配置
│  ├─ src/main/resources/application.yml
│  ├─ src/test/             JUnit 单测
│  └─ sql/                  建库与导入脚本
└─ package.json
```

## 环境要求

- JDK 17+
- Maven 3.8+
- Node.js 18+
- MySQL 8.x
- Redis 6+（未启动时登录会失败，因为 token 存 Redis）

## 数据库初始化

在 `backend/sql/` 目录下，按需选择一种方式：

**方式一：全新环境（推荐）**

```bash
mysql -u root -p < schema.sql
```

`schema.sql` 会创建数据库 `teacher_photo`、全部业务表、维度/部门/账号/示例教师数据。

**方式二：已有旧库升级（不丢数据）**

```bash
mysql -u root -p teacher_photo < migration_2026-12.sql
```

补齐 `t_achievement(_file)`、`t_edu_record(_file)`、`t_monthly_hours`、`t_operation_log`，并为 `t_score` 增加 `manual`、为成果/继续教育增加 `audit_remark`。

**可选：导入完整真实数据**

按以下顺序执行（会覆盖/追加对应表数据）：

```bash
mysql -u root -p teacher_photo < import_depts.sql
mysql -u root -p teacher_photo < import_users.sql
mysql -u root -p teacher_photo < import_teachers.sql
mysql -u root -p teacher_photo < import_training.sql
mysql -u root -p teacher_photo < import_scores.sql
mysql -u root -p teacher_photo < import_scores_growth.sql
```

> 注意：`import_users.sql` 与 `import_teachers.sql` 的工号均为 `T001~T016`，两者必须配套使用。

## 启动

**后端**（端口 8080）：

```bash
cd backend
mvn spring-boot:run
```

数据库连接、Redis 地址在 `backend/src/main/resources/application.yml` 中修改。默认 MySQL 账号 `root/root`。

**前端**（端口 5173，Vite 已配置 `/api` 代理到 8080）：

```bash
npm install
npm run dev
```

**测试**：

```bash
npm test                 # 前端单测
cd backend && mvn test   # 后端单测
```

## 演示账号

| 角色 | 登录工号 | 密码 | 说明 |
| --- | --- | --- | --- |
| 校级管理者 | `satc_cj7x3` | `Cjj6#Sc9!Hx` | 全校数据、系统管理 |
| 部门管理者 | `dept01` | `123456` | 智能控制与应用 |
| 青年教师 | `teacher01` | `123456` | 关联教师档案 T001 |

其余教师账号见 `backend/sql/import_users.sql`。所有账号都可在登录后通过右上角「修改密码」自助改密。

## 环境变量

| 变量 | 默认值 | 用途 |
| --- | --- | --- |
| `REDIS_HOST` / `REDIS_PORT` / `REDIS_PASSWORD` | `localhost` / `6379` / 空 | Redis 连接 |
| `UPLOAD_DIR` | `./uploads` | PDF 资料存储根目录 |
| `AI_ENABLED` | `false` | 是否启用大模型点评 |
| `AI_API_KEY` / `AI_BASE_URL` / `AI_MODEL` | 空 / `https://api.deepseek.com` / `deepseek-chat` | 大模型配置，未启用时走规则引擎 |

## 评分口径

四维评分规则（教学实绩 / 科研产出 / 教研发展 / 专业成长）的分值、系数、封顶与优秀/合格/预警阈值集中在 `application.yml` 的 `app.score` 下，对应 `ScoreProperties`。师德师风由一票否决规则统一生成（无问题 100 / 有问题 0），不允许手工录入。

管理端可在「数据维护 → 评分录入」对四维做手工评分；手工分（`t_score.manual = 1`）不会被规则计算覆盖，删除手工分后恢复规则计算。

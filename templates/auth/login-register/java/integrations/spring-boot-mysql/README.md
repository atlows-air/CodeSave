# Spring Boot + MySQL 接入

`src/` 内这组源码给 Java 主模板增加 Controller 和 MySQL 账号、会话存储：`AuthController.java` 与 `MysqlAuthStore.java`。Controller 使用 Spring MVC 的 Servlet API 返回 JSON，不要求页面，也不要求用户在请求里写“Spring MVC”。它不是新的索引项，也不是生产认证；仅作本机接入，不放到公网或代理后。

## 本目录各文件夹的职责

| 目录 | 放什么 | 应用方式 |
| --- | --- | --- |
| `src/` | Controller 处理 HTTP 请求，MySQL 存储实现读写账号和会话 | 选此接入后，与主模板 4 个核心文件按项目现有分层分别复制，补齐新文件的包名和导入 |
| `config/` | `mysql.datasource.yml`、`mysql.datasource.properties`，只含从环境变量取值的 MySQL 数据源设置 | 按目标格式选一份，先确认目标配置文件再合入 |
| `database/` | `schema.mysql.sql`，定义用户和会话表 | 先检查已有表，只有明确授权才执行 |
| `dependencies/` | `pom.dependencies.xml`，列出 Web、JDBC、MySQL 驱动和密码库依赖 | 比对现有 POM，仅在单独同意后补缺，不覆盖完整 POM |

源码复制不会自动应用其他三个资源目录。下面分别说明复制、配置、依赖和验证步骤。

## 复制源码

- 明确需要 Spring Boot 登录注册接口和 MySQL 时，把这两个文件与主模板的 4 个 Java 文件按项目现有分层分别放置，例如 Controller 进入已被 Spring 扫描的 controller 包，服务进入 service 包，存储进入项目采用的存储包。调整新文件的包名和跨包导入，不替换已有认证、路由或启动类。
- 接入已验证 Java 17 编译目标、Spring Boot 3 MVC 和 MySQL 8。具体看项目是否已有 Jakarta Servlet、Spring MVC、Jackson、MySQL Connector/J、普通 MySQL `DataSource` 和 Bouncy Castle `bcprov-jdk18on`，不要只比较框架版本号。运行所需的数据源可沿用已有配置或按下节添加，未配置时不代表已接通。缺依赖时不擅自改 POM。
- 示例仍用原 scrypt 校验和 Cookie 路由，保留既有 MySQL 表和账号。[建表 SQL](database/schema.mysql.sql) 另供维护者审核，只有明确授权后才对选定的开发库执行；不会在启动时建表或自动执行迁移。已有表先检查，不重复建表。

接口前缀为 `/api/codesave/auth`（相对项目 Servlet context）：`POST /register`、`POST /login`、`GET /me`、`POST /logout`。注册、登录发送 `username` 和 `password` JSON 字段；退出可发送 `{}`。注册不自动登录，登录发放 HttpOnly Cookie。

## 配置 MySQL（先问，再写）

如果尚未明确选择，必须先问是否合入片段（即使已有可用数据源，也要提供“不写入、沿用现状”），以及合入哪个文件：`dev`（`application-dev.*`）、`local`（`application-local.*`）或主配置 `main`（不带 profile 的 `application.*`）。在用户明确同意且指定文件前，不改配置；拒绝时只提供片段和手动步骤。

- 按目标文件格式采用 [YAML 片段](config/mysql.datasource.yml)（适用于 `.yml` / `.yaml`）或 [properties 片段](config/mysql.datasource.properties)。片段只包含 MySQL 数据源的 URL、用户名、密码，分别读取 `CODESAVE_MYSQL_URL`、`CODESAVE_MYSQL_USERNAME`、`CODESAVE_MYSQL_PASSWORD`，没有默认值。运行时由用户提供环境变量，URL 应为 `jdbc:mysql://...`；不要把真实凭据写进源码、配置或日志。
- YAML 只合并到已有的 `spring` / `datasource` 节点，不新建重复节点；properties 只追加尚未定义的键。相同值跳过，已有不同值或数据源归属不清时停止并报告，不覆盖、不顺带改其他配置。已有多数据源、多个同名候选或多文档 YAML 无法确定位置时先问。目标文件不存在时，另行确认是否创建，不擅自新建或切换激活 profile。
- 配置合入不是建表授权。只有用户另外明确要求时才处理数据库，且不写入真实测试账号。

## Maven 依赖和验证

[依赖片段](dependencies/pom.dependencies.xml) 是清单，不是完整 POM。采用 Spring Boot 依赖管理的 Maven 项目先核对已有依赖，只在用户单独同意后补缺；不覆盖 `pom.xml`，不自动引入依赖。

在隔离的本机测试库和已批准的配置下，用项目已有测试验证注册返回 201、登录返回会话 Cookie、携带 Cookie 访问 `/me` 返回账号、退出后访问 `/me` 返回 401。不使用真实账号或业务库验证。

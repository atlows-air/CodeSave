# Spring Boot 3 + MySQL 登录注册模板

这是给**已有 Java 17+ / Maven / Spring Boot 3 MVC 项目**添加注册、登录、当前会话查询和退出的本机开发模板。`files/` 只有三个 Java 文件，没有 POM、应用配置、启动类或前端页面。它不是生产认证方案，不要放到公网、代理或转发请求的入口后使用。它也不会自动保护目标项目的其他路由。

## 先检查，再复制

1. 只读检查目标 POM、应用配置和 Java 源码。目标应已使用 Spring MVC、Jackson、MySQL Connector/J，并有可注入的 MySQL 8 `javax.sql.DataSource`（唯一或已有 `@Primary`）；还需已有 Bouncy Castle `bcprov-jdk18on` 供固定 scrypt 实现使用。数据源须是普通池化或独立连接数据源，不使用会加入调用方事务的代理。缺依赖、数据源不匹配、已有认证或路由冲突时，先报告，不替换认证，不修改 POM、应用配置、启动类或安全策略。
2. 将 `files/src/main/java/codesave/auth/` 下三个 `.java` 文件复制到目标项目**已被 Spring 扫描**的包下面。例如启动类在 `com.example.app`，应复制到 `src/main/java/com/example/app/codesave/auth/`，并只把这三个新文件的 `package codesave.auth;` 改为 `package com.example.app.codesave.auth;`。有符合扫描范围的原包时可原样复制；不新增或调整扫描配置。复制前比较三个最终文件路径及内容，不覆盖不同文件。
3. `schema.mysql.sql` 是给维护者手动审核、执行的建表脚本，不在待复制目录内。只在明确许可后对指定的本机开发库执行；如果表已存在，先核对用途和结构。模板不在启动时建表、运行迁移或读取明文连接密码。超期会话立即失效；需要回收已过期的记录时，可由维护者在开发库中清理 `expires_at <= UNIX_TIMESTAMP()` 的行。
4. 在目标项目运行原有构建和测试，例如 `mvn test`。确认目标既有安全规则允许在本机验证这些路由；无法验证时报告原因，不关闭或放宽安全规则。不要把真实账号、连接凭据或请求体写进日志或提交到 Git。

## 接口

下表各路径均相对目标项目的 Servlet context path，接口前缀为 `/api/codesave/auth`。

| 方法 | 路径 | 正常结果 |
| --- | --- | --- |
| `POST` | `/register` | `201`；注册后不自动登录 |
| `POST` | `/login` | `200`；设置仅供该路由使用的 HttpOnly 会话 Cookie |
| `GET` | `/me` | `200`；返回 `username`，无有效会话时为 `401` |
| `POST` | `/logout` | `200`；立即撤销会话并清除 Cookie |

注册、登录请求为 JSON：`{"username":"demo_user","password":"example-only-passphrase"}`。退出请求可发 JSON `{}`。用户名为 3–24 位字母、数字或下划线，不区分大小写；注册密码为 15–128 字符；重复注册返回 `409`，错误密码返回 `401`。登录默认有效 8 小时，浏览器刷新后 Cookie 仍有效。请在同源本机页面访问，不启用跨域。模板没有提供页面，也不会改变目标项目已有的认证方式。

认证规则、scrypt 实现和会话令牌处理沿用固定 Java 模板 `java-template-v1`（`b5d8f656e948743ceb79781422e04d36e32354fd`）；HTTP 接入和存储层分别适配为 Spring MVC 和 MySQL，不是原 SQLite Demo 的逐字节副本。

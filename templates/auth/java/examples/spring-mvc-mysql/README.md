# Spring MVC + MySQL 接入示例

这只是给主模板增加 HTTP 入口和 MySQL 存储的**本机示例**，不是新的模板索引项，也不是生产认证。不要部署到公网或代理、转发入口后。主模板没有这两项依赖。

- 示例验证过 Java 17 编译目标、Spring Boot 3 MVC 和 MySQL 8。仅示例的 HTTP 类使用 Jakarta Servlet。判断其他 Spring 环境能否使用时看项目已有的 Web API，不要只比较版本号。示例需要现成的 Spring MVC、Jackson、MySQL Connector/J、可注入的普通 MySQL `DataSource` 和 Bouncy Castle `bcprov-jdk18on`；不擅自安装依赖或改配置。
- 明确需要这个接入时，把示例中的两个 `.java` 文件放进主模板所在的 Spring 扫描包，只按需映射新文件的包名，不改原有配置、认证或启动类。示例复用原 MySQL 表、scrypt 参数和 Cookie 路由，不把已有用户切换到主模板提供的 PBKDF2 实现。
- 已有 `codesave_auth_user` 和 `codesave_auth_session` 时先核对结构和用途，不重复建表。`schema.mysql.sql` 仅供人工审核；没有明确授权不得在目标库执行，应用启动也不会应用它。过期会话会失效；本机库清理过期数据由维护者负责。

接口路径为项目 Servlet context 下的 `/api/codesave/auth`：`POST /register`、`POST /login`、`GET /me`、`POST /logout`。登录发放 HttpOnly Cookie；注册不自动登录。注册、登录发送 `username` 和 `password` JSON 字段，退出可发送 `{}`。不改变目标项目其他接口的认证方式。

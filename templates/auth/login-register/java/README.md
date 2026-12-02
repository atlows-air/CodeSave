# Java 登录注册模板

一份 Java 8+ 源码，负责注册、校验密码、查询当前会话和退出。`src/` 只使用 JDK API：**不依赖 Maven、Spring Boot、MySQL 或其他第三方库**。这是给现有项目复用的本机开发起点，不是独立应用，也不是可直接上线的认证方案。

## 目录职责与复制范围

| 本模板下的目录 | 内容与用途 | 是否复制到项目 |
| --- | --- | --- |
| `src/` | 4 个共用 Java 文件：登录注册服务、存储接口、异常和密码摘要实现 | 选择本模板后逐文件复制；路径、包名和导入按项目现有结构映射 |
| `integrations/` | 内存和 Spring Boot + MySQL 两种可选接入，各自的 README 解释适用条件 | 不整目录复制，只取选定接入的源码 |
| `integrations/in-memory/src/` | `InMemoryAuthStore.java`，在内存中保存账号和会话 | 选内存方案时额外复制，与核心共 5 个 Java 文件 |
| `integrations/spring-boot-mysql/src/` | `AuthController.java` 和 `MysqlAuthStore.java`，提供 HTTP 接口和 MySQL 存储 | 选此方案时额外复制，与核心共 6 个 Java 文件 |
| `integrations/spring-boot-mysql/config/` | YAML 与 properties 两种 MySQL 环境变量片段 | 不随源码复制；先问用户合入 dev、local、主配置还是不写入 |
| `integrations/spring-boot-mysql/database/` | 用户和会话表的建表 SQL | 人工审核，执行另需明确授权 |
| `integrations/spring-boot-mysql/dependencies/` | Maven 依赖片段，供检查项目缺少哪些依赖 | 不覆盖 POM，补依赖另行确认 |
| `tests/` | `PortableSmoke.java`，验证注册、密码校验、会话、退出和过期行为 | 不随模板复制，维护者按下文运行 |

主目录及每个接入目录的 `README.md` 都是使用说明，不作为业务源码复制。核心只负责认证逻辑；选定接入的源码补上具体存储或 HTTP 入口，两部分一起使用。

## 文件放在哪里

本仓库的 `src/` 平铺归档源码，`package codesave.auth` 是便于维护测试的原始包名。两者都不要求目标项目沿用。Skill 先查看项目已有的源码根目录、模块和分层，再为每个文件确定实际路径和包名；引用分到其他包的模板类时，补齐新文件的 import。

例如 Controller 可放到 controller 包，AuthService 放到 service 包，AuthStore 与 MySQL 实现可按项目习惯放到不同存储包，异常类和密码工具也可单独放置。可以分多个目录，但源码应处于同一可编译模块或已有依赖可达的模块内。复制前先展示逐文件的路径、包名和所选模块，通过原生选择卡或明确输入确认，不能只通知后就创建。可以选择沿用实际分层、按职责建包，或集中到用户指定的包；同意 MySQL 或配置合入不等于确认包名。不自动创建 Maven 布局或多模块依赖。

## 接入方法

1. 先检查目标项目是否已有认证。已有实现时不并行添加一套，也不替换原认证。复制 `src/` 下的 Java 文件；模板源码平铺在 `src/`，逐文件采用目标项目的目录和包名，并补齐新文件之间的跨包导入，不改变业务逻辑和现有项目配置。
2. 使用项目已有的用户和会话存储实现 `AuthStore`，再创建 `AuthService`。只有已经有可用存储时，核心才能持久保存用户；复制源码不会自动创建数据库表，也不会自动添加 HTTP 接口。要接到现有 Controller 或业务入口，先确认接线范围。
3. 新的独立用户存储可选 `new AuthService(store, new Pbkdf2PasswordHasher())`（JDK 的 PBKDF2-HMAC-SHA256）。如复用现有用户，必须沿用实际的密码校验策略、既有表和授权规则；示例不自动转换已有哈希，也不支持任意密码记录格式。接口需要存储账户标识、16 字节盐和 32 字节摘要，不匹配时先检查适配方案。
4. 在目标项目用原有构建和测试验证。按实际 API、依赖和运行场景判断兼容性，不要求 Spring Boot 版本号与示例相同。不修改已有 POM、组件扫描或安全策略，不自动建表或迁移。默认不改应用配置；选择 MySQL 接入且明确同意后，才可在指定配置文件合入 MySQL 专用片段。

用户名为 3–24 位字母、数字或下划线，忽略大小写；注册密码为 15–128 字符；注册后需要手动登录，会话默认 8 小时，退出后立即失效。服务返回会话令牌，存储只接收令牌的哈希；调用方不应记录密码或令牌。

## 能选什么

| 方案 | 账号存在哪里 | 是否包含 HTTP 接口 | 实际复制 |
| --- | --- | --- | --- |
| 仅通用核心 | 由目标项目实现存储接口 | 否，仅 Java 方法 | 4 个核心文件 |
| [内存本机演示](integrations/in-memory/README.md) | 内存，重启清空 | 否 | 核心 + 1 个存储文件 |
| [Spring Boot + MySQL](integrations/spring-boot-mysql/README.md) | MySQL，重启保留 | 是，Controller 提供 4 个本机接口 | 核心 + Controller + JDBC 存储 |

不提供页面、角色权限、密码重置或生产认证。缺少的组合（如内存 + HTTP）要另行接线，不能当作现成模板。每种接入只复制它的 `src/`；配置、SQL 和依赖片段在对应接入目录中单独审核。

如需配套页面，可另外选择 [HTML/CSS/JavaScript 静态登录注册模板](../../../frontend/login-register/html-css-js/README.md)。它的同源接口模式可对接本模板的 Spring Boot + MySQL 接口，不会随 Java 源码默认复制。

## 维护者验证

在本模板目录用实际 JDK 8 执行以下命令（PowerShell）。测试文件不会随模板复制。

```powershell
$classes = Join-Path ([IO.Path]::GetTempPath()) ([Guid]::NewGuid().ToString('N'))
New-Item -ItemType Directory -Path $classes | Out-Null
$sources = Get-ChildItem -Path 'src/*.java' | Select-Object -ExpandProperty FullName
javac -encoding UTF-8 -d $classes @sources integrations/in-memory/src/InMemoryAuthStore.java tests/PortableSmoke.java
java -cp $classes codesave.auth.PortableSmoke
```

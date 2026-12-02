# CodeSave · 功能源码模板库

目录按 **领域 → 可独立接入的功能 → 技术栈** 组织。先查 [模板索引](catalog.json)，再读具体模板的说明。当前可用：[Java 登录注册](templates/auth/login-register/java/README.md)；支持只用 Java 核心、内存本机演示或 Spring Boot + MySQL 接口。

## 领域

| 目录 | 放什么 |
| --- | --- |
| `templates/auth/` | 身份认证与授权领域；目前仅提供登录注册与会话功能。 |
| `templates/database/` | 数据库连接、迁移和通用数据访问。 |
| `templates/api/` | 本系统对外提供的接口、参数校验和统一响应。 |
| `templates/frontend/` | 页面、组件和浏览器端交互。 |
| `templates/integrations/` | 接入外部服务，例如邮件、对象存储或第三方 Webhook。 |
| `templates/logging/` | 可独立复用的日志方案，例如请求日志、异常日志和日志轮转。 |

领域不是功能。登录、注册、退出和会话目前共享一套规则，归为 `auth/login-register`。将来的权限管理、密码重置若有独立源码，才分别登记；占位目录不算可用模板。

## 怎样登记和使用模板

- 模板位置为 `templates/<domain>/<feature>/<stack>/`。索引 v2 以 `(domain, feature, stack)` 唯一定位，`path` 为对应仓库相对目录。旧 `auth/java` 入口已迁移；不保留重复源码。不为兼容的 JDK 或框架版本重复建模板。
- 每个模板的 `README.md` 说明用途、非目标、方案、前置条件、使用和验证步骤。`src/` 是共用源码，路径保留目标工程布局（例如 `src/main/java/…`）。`tests/` 只供维护者验证。
- 可选实现放 `integrations/<接入方式>/`：该目录自带 `README.md` 和 `src/`。需要时才建 `config/`（环境变量配置）、`database/`（手动 SQL）或 `dependencies/`（依赖说明或构建片段），不建空目录。它们不混入源码，不是待覆盖的应用配置或完整 POM。
- Skill 先检查项目已有功能，展示实际可用选项，随后只复制核心及选定接入的 `src/`。预检冲突，不覆盖不同内容；遵守模板的包名映射要求。配置写入、修改 POM 和执行 SQL 分别需要明确同意；选择接入不等于批准这些操作。

# CodeSave

CodeSave 是供 AI Skill 查询和复制的代码模板仓库。目录按**功能 → 技术栈**组织；仓库根目录的 `catalog.json` 是判断模板是否可用的唯一依据。当前已有 Spring Boot + MySQL 登录注册模板；其他分类仍只有占位。

## 功能分类

| 目录 | 放什么 |
| --- | --- |
| `templates/auth/` | 登录、注册、退出和会话管理。 |
| `templates/database/` | 数据库连接、迁移和通用数据访问。 |
| `templates/api/` | 本系统对外提供的接口、参数校验和统一响应。 |
| `templates/frontend/` | 页面、组件和浏览器端交互。 |
| `templates/integrations/` | 接入外部服务，例如邮件、对象存储或第三方 Webhook。 |
| `templates/logging/` | 可独立复用的日志方案，例如请求日志、异常日志和日志轮转。 |

同一功能的不同技术栈放在同一分类下。包含完整登录逻辑的模板放 `auth`，即使也附带页面或少量日志代码；只有独立的日志模板才放 `logging`。

## 登记新模板

每份模板放在 `templates/<feature>/<stack>/`。例如，Spring Boot 认证模板可放在 `templates/auth/java-spring-boot/`。

- 模板目录的 `README.md` 说明适用条件、依赖、接入步骤和验证方法。
- `files/` 存放要复制的源码与配套文件。目录结构相对于接入说明指定的目标目录；模板说明本身不复制。
- 在 `catalog.json` 的 `templates` 数组登记一条记录，包含 `feature`（功能分类）、`stack`（技术栈）、`path`（不带尾部斜杠的仓库相对模板目录）和 `description`（简短用途）。`feature` 与 `stack` 组合唯一，`path` 必须对应 `templates/<feature>/<stack>`。
- 索引格式版本是 `schema_version: 1`。只有准备好可复制内容的模板才登记；`.gitkeep` 只是占位，不登记，也不复制。

## Skill 使用约定

1. 按功能和技术栈准确查询索引。未命中就报告没有对应模板，不自行生成替代实现。
2. 命中后先阅读模板的 `README.md`，确认适用条件和目标路径，只复制 `files/` 下的内容，默认保持相对路径和内容不变。若模板说明明确规定了 Java 包名映射，只允许移动新文件到对应包目录并调整这些文件的 `package` 声明，不修改目标项目已有文件。
3. 复制前检查所有目标路径：现有内容相同的文件可保留；如果同名文件内容不同，或者文件与目录冲突，先报告冲突并停止，不静默覆盖。

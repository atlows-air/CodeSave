# CodeSave · 功能源码模板库

目录按 **领域 → 可独立接入的功能 → 技术栈** 组织。先查 [模板索引](catalog.json)，再读具体模板的说明。当前可用：[Java 登录注册](templates/auth/login-register/java/README.md)（核心、内存或 Spring Boot + MySQL）和[静态登录注册页面](templates/frontend/login-register/html-css-js/README.md)（HTML/CSS/JavaScript，内存演示或同源接口）。

## 领域

| 目录 | 放什么 |
| --- | --- |
| `templates/auth/` | 身份认证与授权领域；目前仅提供登录注册与会话功能。 |
| `templates/database/` | 数据库连接、迁移和通用数据访问。 |
| `templates/api/` | 本系统对外提供的接口、参数校验和统一响应。 |
| `templates/frontend/` | 页面、组件和浏览器端交互；目前提供 `login-register/html-css-js` 静态登录注册页面。 |
| `templates/integrations/` | 接入外部服务，例如邮件、对象存储或第三方 Webhook。 |
| `templates/logging/` | 可独立复用的日志方案，例如请求日志、异常日志和日志轮转。 |

领域不是功能。登录、注册、退出和会话目前共享一套规则，归为 `auth/login-register`。将来的权限管理、密码重置若有独立源码，才分别登记；占位目录不算可用模板。

## 怎样登记和使用模板

### 目录分别负责什么

下面以现有的登录注册模板为例。`auth` 是领域，`login-register` 是具体功能，`java` 是技术栈；同领域的权限管理等独立功能以后放在自己的功能目录下。

```text
templates/auth/login-register/java/
├── README.md                 # 模板能力、可选方案、接入和验证说明
├── src/                      # 各种接入方式共用的 Java 核心源码
├── integrations/             # 根据用户选择添加的接入代码和资源
│   ├── in-memory/            # 内存存储：重启后账号和会话清空
│   │   ├── README.md         # 内存方案的用途和调用方法
│   │   └── src/              # 内存存储实现
│   └── spring-boot-mysql/    # Spring Boot 接口与 MySQL 持久化
│       ├── README.md         # 接口、依赖、配置和接入步骤
│       ├── src/              # Controller 与 MySQL 存储实现
│       ├── config/           # 只引用环境变量的 MySQL 配置片段
│       ├── database/         # MySQL 建表 SQL
│       └── dependencies/     # Maven 依赖片段
└── tests/                    # 验证模板行为的测试源码
```

| 目录或文件 | 负责什么 | Skill 如何使用 |
| --- | --- | --- |
| 根目录 `catalog.json` | 登记实际可用的领域、功能、技术栈和模板路径 | 先查询索引，再读取对应模板说明 |
| 模板 `README.md` | 解释提供什么、缺少什么、有哪些方案和使用步骤 | 选择方案前读取并向用户说明 |
| 模板 `src/` | 共用的功能源码 | 按目标项目逐文件确定路径、包名和导入后复制 |
| `integrations/` | 某个功能的不同接入方式 | 展示选择，只取选定方案；与仓库顶层的外部服务领域 `templates/integrations/` 含义不同 |
| 接入目录 `src/` | 该方案额外需要的接口或存储实现 | 与共用源码一起预检并复制 |
| 接入目录 `config/` | 可合入现有应用配置的片段 | 用户选定目标配置后再合入，不随源码直接复制 |
| 接入目录 `database/` | 该方案所需的表结构 SQL | 供审核，获得数据库操作授权后才执行 |
| 接入目录 `dependencies/` | Maven 等依赖清单或片段 | 核对项目已有依赖，单独获准后补缺，不覆盖整个构建文件 |
| 模板 `tests/` | 检查模板功能是否仍正常 | 维护和验证时运行，不作为业务源码复制 |

`src/` 中的核心与选定接入的 `src/` 各有职责：例如选择 MySQL 后，共用核心处理登录规则，接入源码提供 HTTP Controller 和数据库读写。配置、SQL 和依赖分别审核，不混在复制的源码中。

### 登记规则与接入约定

- 模板位置为 `templates/<domain>/<feature>/<stack>/`。索引 v2 以 `(domain, feature, stack)` 唯一定位，`path` 为对应仓库相对目录。旧 `auth/java` 入口已迁移；不保留重复源码。不为兼容的 JDK 或框架版本重复建模板。
- 每个模板的 `README.md` 说明用途、非目标、方案、前置条件、使用和验证步骤。`src/` 平铺保存源码，目标路径由项目已有布局决定。Java 文件按需调整新文件的 package/import；前端文件保持相对资源引用有效。`tests/` 只供维护者验证。
- 可选实现放 `integrations/<接入方式>/`：该目录自带 `README.md` 和 `src/`。需要时才建 `config/`（环境变量配置）、`database/`（手动 SQL）或 `dependencies/`（依赖说明或构建片段），不建空目录。它们不混入源码，不是待覆盖的应用配置或完整 POM。
- Skill 先检查项目已有功能，展示实际可用选项，并在复制前列出每个文件的目标路径与 Java 包名（非 Java 文件确认资源目录），通过原生选择卡或用户明确输入收集落点确认后，再复制核心及选定接入的 `src/`。项目文档中的旧 Demo 路径只是待核实线索，不是必须存在的目录。预检冲突，不覆盖不同内容；遵守模板的逐文件路径、包名与导入映射要求。配置写入、修改 POM 和执行 SQL 分别需要明确同意；选择接入不等于批准这些操作。

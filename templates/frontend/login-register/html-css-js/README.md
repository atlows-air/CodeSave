# 静态登录注册页面 · HTML / CSS / JavaScript

中文双栏页面：左侧为登录和注册表单，右侧为装饰性品牌区域；手机上收起右侧区域。无需前端框架、包管理器、CDN、外部图片或构建步骤。

## 提供什么

| 方式 | 提供的能力 | 账号和会话 |
| --- | --- | --- |
| `demo`（默认） | 登录/注册切换、输入校验、密码显示、重复账号和错误密码提示、登录成功状态、退出 | 浏览器当前页面内存，刷新即清空；不是生产认证 |
| `api` | 同一套页面调用后端的注册、登录、会话查询和退出接口 | 后端保存账号，使用同源 HttpOnly Cookie，页面不读写令牌 |

两种方式均提供键盘操作、输入框标签、可访问错误提示、加载状态、防止重复提交和移动端布局。注册后需要手动登录。不包含验证码、OAuth、找回密码、账号管理或业务首页。

默认内存演示的密码以随机盐和浏览器 PBKDF2 摘要暂存在当前页面，不写入 localStorage、sessionStorage 或 Cookie。刷新后重新初始化演示账号。演示账号为 `demo_user` / `demo-only-passphrase`，也可点「填入演示账号」。请只使用测试密码。浏览器演示的摘要不与服务端密码格式共享，也不参与数据库迁移。

## 各目录负责什么

```text
html-css-js/
├── README.md          # 能力、使用方式、接口约定和复制说明
├── src/
│   ├── index.html     # 页面结构、表单、对话框及两项运行设置
│   ├── styles.css     # 布局、配色、组件样式和手机适配
│   └── auth.js        # 交互、校验、内存演示和同源接口调用
└── tests/
    └── test_auth.py   # 维护者运行的浏览器交互测试，不复制到业务项目
```

Skill 读取说明、展示可选方式后，仅复制 `src/` 的三个文件。文件直接归档在 `src/` 下，不要求目标项目保留该层目录。复制前先向用户展示并确认这三个文件的实际目标路径；根据项目情况，把它们放在同一个静态资源目录，例如 `public/account/` 或 Spring Boot 项目的静态资源目录。页面相对引用 `styles.css` 与 `auth.js`，如需分开放置，需要同步调整这两个引用，复制前检查全部目标路径，不覆盖已有的不同内容。

本模板没有 Maven 依赖、数据库 SQL、单独的应用配置或 `integrations/`。两种运行方式是页面已有的选项，不需要创建两份模板。

## 本地查看

进入本模板的 `src/` 目录后启动一个仅绑定本机的静态服务：

```powershell
python -m http.server 8765 --bind 127.0.0.1
```

浏览器打开 `http://127.0.0.1:8765/index.html`。默认无需后端即可体验注册、登录和退出；关闭服务可按 Ctrl+C。页面可直接作为普通静态文件使用，浏览器演示的密码摘要需要 Web Crypto，推荐通过 localhost 或 HTTPS 查看。

## 接入后端

编辑**新复制的** `index.html` 根元素，只调整页面设置：

```html
<html lang="zh-CN" data-auth-mode="api" data-auth-api-base="/api/codesave/auth">
```

接口前缀必须与页面同源。后端设置了 context path 时，将它包含在前缀内，例如 `/my-app/api/codesave/auth`。不同端口也属于不同源，不通过关闭浏览器安全限制或自动启用 CORS 处理。页面和接口应由同一站点提供，且目标项目原有安全策略应允许相应请求。

| 方法 | 前缀下的路径 | JSON 请求 | 成功 JSON / 状态 |
| --- | --- | --- | --- |
| POST | `/register` | `{"username":"demo_user","password":"example-only-passphrase"}` | `{"username":"demo_user"}` / 201，注册后手动登录 |
| POST | `/login` | 同上 | `{"username":"demo_user"}` / 200，并由服务端设置会话 Cookie |
| GET | `/me` | 无 | `{"username":"demo_user"}` / 200；未登录为 401 |
| POST | `/logout` | `{}` | `{"ok":true}` / 200，并由服务端撤销会话 |

错误响应为 `{"error":"用户可读的说明"}`；页面也会处理网络错误、超时和响应格式错误。用户名 3–24 位字母、数字或下划线；注册密码 15–128 字符，确认密码只在浏览器校验、不发往后端。页面加载时会查询 `/me` 恢复已有后端会话。

现有 [Java 登录注册的 Spring Boot + MySQL 接入](../../../auth/login-register/java/integrations/spring-boot-mysql/README.md) 符合该约定。该后端目前只接受本机同源请求，配套页面也应在本机同源提供。页面本身不新增 Controller 或 MySQL；是否复制后端模板、合入环境变量配置、修改依赖或执行 SQL，按对应模板流程分别处理。

## 维护者验证

页面使用时不需要测试依赖。维护测试需要 Python、Playwright 和本机浏览器（默认 Windows Edge）；安装好的测试环境中运行：

```powershell
python tests/test_auth.py
```

可通过 `CODESAVE_BROWSER_PATH` 指定其他 Chromium 浏览器可执行文件。测试临时启动本机静态服务器，覆盖注册、登录、退出、校验、键盘切换、手机布局及模拟后端响应；不连接业务数据库。

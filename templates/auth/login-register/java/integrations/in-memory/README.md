# Java 8 无数据库的本机演示

## 目录职责

本目录的 `src/main/java/codesave/auth/` 只有 `InMemoryAuthStore.java`，负责在内存中保存账号和会话。选择内存方案时，Skill 将它与主模板 `src/` 的 4 个 Java 文件一起复制。这里的 `README.md` 负责说明接法，不复制到业务项目。本方案无需额外的 `config/`、`database/` 或 `dependencies/` 目录，也没有 HTTP Controller。

## 使用方法

如明确需要本机演示，将 `src/main/java/codesave/auth/InMemoryAuthStore.java` 和主模板的 Java 文件放进同一个 Java 包（如有包名调整，两边保持一致）。不会改项目配置、连接数据库或启动 Web 服务。应用退出后账号和会话都丢失，不用于公网、多实例或持久化场景。

由项目已有的调用入口运行示例，或者在测试中创建服务：

```java
AuthService auth = new AuthService(new InMemoryAuthStore(), new Pbkdf2PasswordHasher());
auth.register("demo_user", "example-only-passphrase");
AuthService.Session session = auth.login("demo_user", "example-only-passphrase");
auth.getCurrentUser(session.token());
auth.logout(session.token());
```

验证：注册后登录应能查到当前用户；退出后应查不到。创建新的内存存储后，原账号不应再能登录。无需依赖片段、配置文件或 SQL。

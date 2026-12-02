# Java 8 无数据库的本机演示

如明确需要本机演示，将 `InMemoryAuthStore.java` 和主模板的 Java 文件放进同一个 Java 包（如有包名调整，两边保持一致）。不会改项目配置、连接数据库或启动 Web 服务。应用退出后账号和会话都丢失，不用于公网、多实例或持久化场景。

由项目已有的调用入口运行示例，或者在测试中创建服务：

```java
AuthService auth = new AuthService(new InMemoryAuthStore(), new Pbkdf2PasswordHasher());
auth.register("demo_user", "example-only-passphrase");
AuthService.Session session = auth.login("demo_user", "example-only-passphrase");
auth.getCurrentUser(session.token());
auth.logout(session.token());
```

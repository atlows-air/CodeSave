package codesave.auth;

import com.fasterxml.jackson.databind.JsonNode;
import jakarta.servlet.http.HttpServletRequest;
import org.bouncycastle.crypto.generators.SCrypt;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.sql.DataSource;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Local demo endpoints; not a security filter for the host application. */
@RestController
@RequestMapping(path = AuthController.BASE_PATH, produces = MediaType.APPLICATION_JSON_VALUE)
public final class AuthController {
    public static final String BASE_PATH = "/api/codesave/auth";
    private static final String COOKIE = "codesave_auth_v1";
    private static final Set<String> LOOPBACK = Set.of("127.0.0.1", "::1", "0:0:0:0:0:0:0:1");
    private final AuthService auth;

    public AuthController(DataSource dataSource) {
        this.auth = new AuthService(new MysqlAuthStore(dataSource),
                (password, salt) -> SCrypt.generate(password.getBytes(StandardCharsets.UTF_8), salt, 1 << 15, 8, 3, 32));
    }

    @PostMapping(path = "/register", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Map<String, String>> register(HttpServletRequest request, @RequestBody JsonNode body) {
        requireLocal(request, true);
        String username = auth.register(text(body, "username"), text(body, "password"));
        return response(201).body(Map.of("username", username));
    }

    @PostMapping(path = "/login", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Map<String, String>> login(HttpServletRequest request, @RequestBody JsonNode body,
            @CookieValue(name = COOKIE, required = false) String previousToken) {
        requireLocal(request, true);
        var session = auth.login(text(body, "username"), text(body, "password"), previousToken);
        return response(200).header(HttpHeaders.SET_COOKIE,
                cookie(request, session.token(), session.maxAgeSeconds())).body(Map.of("username", session.username()));
    }

    @GetMapping("/me")
    public ResponseEntity<Map<String, String>> currentUser(HttpServletRequest request,
            @CookieValue(name = COOKIE, required = false) String token) {
        requireLocal(request, false);
        String username = auth.getCurrentUser(token).orElseThrow(() -> new AuthException(401, "请先登录。"));
        return response(200).body(Map.of("username", username));
    }

    @PostMapping(path = "/logout", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Map<String, Boolean>> logout(HttpServletRequest request,
            @CookieValue(name = COOKIE, required = false) String token) {
        requireLocal(request, true);
        auth.logout(token);
        return response(200).header(HttpHeaders.SET_COOKIE, cookie(request, "", 0)).body(Map.of("ok", true));
    }

    @ExceptionHandler(AuthException.class)
    public ResponseEntity<Map<String, String>> rejected(AuthException exception) {
        return response(exception.status()).body(Map.of("error", exception.getMessage()));
    }

    @ExceptionHandler(AuthStore.AccessException.class)
    public ResponseEntity<Map<String, String>> databaseUnavailable() {
        return response(503).body(Map.of("error", "认证数据暂不可用，请检查 MySQL 数据源和表结构。"));
    }

    private static ResponseEntity.BodyBuilder response(int status) {
        return ResponseEntity.status(status).header(HttpHeaders.CACHE_CONTROL, "no-store");
    }

    private static String cookie(HttpServletRequest request, String value, int seconds) {
        return ResponseCookie.from(COOKIE, value)
                .httpOnly(true).secure(request.isSecure()).sameSite("Lax")
                .path(request.getContextPath() + BASE_PATH).maxAge(seconds).build().toString();
    }

    private static String text(JsonNode body, String field) {
        JsonNode value = body.path(field);
        return value.isTextual() ? value.textValue() : null;
    }

    private static void requireLocal(HttpServletRequest request, boolean write) {
        String host = request.getServerName().toLowerCase(Locale.ROOT);
        if (host.startsWith("[") && host.endsWith("]")) host = host.substring(1, host.length() - 1);
        if (!LOOPBACK.contains(request.getRemoteAddr()) || !(host.equals("localhost") || LOOPBACK.contains(host))) {
            throw new AuthException(403, "此模板仅接受本机请求。");
        }
        if (!write) return;
        String fetchSite = request.getHeader("Sec-Fetch-Site");
        String origin = request.getHeader(HttpHeaders.ORIGIN);
        String scheme = request.isSecure() ? "https" : "http";
        int port = request.getServerPort();
        String authority = (host.contains(":") ? "[" + host + "]" : host)
                + (port == (request.isSecure() ? 443 : 80) ? "" : ":" + port);
        if ((fetchSite != null && !fetchSite.equals("same-origin") && !fetchSite.equals("none"))
                || (origin != null && !origin.equalsIgnoreCase(scheme + "://" + authority))) {
            throw new AuthException(403, "请通过同源页面发起请求。");
        }
    }
}

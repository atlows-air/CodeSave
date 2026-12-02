package codesave.auth;

/** A safe, user-facing validation or authentication failure. */
public final class AuthException extends RuntimeException {
    private final int status;

    public AuthException(int status, String message) {
        super(message);
        this.status = status;
    }

    public int status() {
        return status;
    }
}

package codesave.auth;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.security.GeneralSecurityException;
import java.util.Arrays;

/** JDK-only hasher for new accounts; not a replacement for an existing hash format. */
public final class Pbkdf2PasswordHasher implements AuthService.PasswordHasher {
    private static final int ITERATIONS = 600_000;

    @Override public byte[] derive(String password, byte[] salt) {
        char[] chars = password.toCharArray();
        PBEKeySpec spec = null;
        try {
            spec = new PBEKeySpec(chars, salt, ITERATIONS, 256);
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("The Java runtime does not provide PBKDF2WithHmacSHA256.", e);
        } finally {
            Arrays.fill(chars, '\0');
            if (spec != null) spec.clearPassword();
        }
    }
}

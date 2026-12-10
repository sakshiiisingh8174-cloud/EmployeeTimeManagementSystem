import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.security.spec.InvalidKeySpecException;
import java.util.Arrays;
import java.util.Base64;
import java.util.Locale;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

/**
 * Handles salted PBKDF2-HMAC-SHA256 password hashing, constant-time verification,
 * password policy checks, and account lockout thresholds.
 */
final class AuthService {
    static final String HASH_PREFIX = "pbkdf2_sha256";
    static final String ALGORITHM = "PBKDF2WithHmacSHA256";
    static final int ITERATIONS = 120_000;
    static final int SALT_BYTES = 16;
    static final int KEY_BITS = 256;
    static final int MIN_PASSWORD_LENGTH = 6;
    static final int MAX_FAILED_ATTEMPTS = 5;
    static final long LOCKOUT_SECONDS = 60;

    private static final SecureRandom RNG = new SecureRandom();

    private AuthService() {}

    static String hashPassword(char[] password) {
        if (password == null || password.length == 0) {
            throw new IllegalArgumentException("Password cannot be empty.");
        }
        byte[] salt = new byte[SALT_BYTES];
        RNG.nextBytes(salt);
        byte[] derived = pbkdf2(password, salt, ITERATIONS, KEY_BITS);
        Base64.Encoder enc = Base64.getEncoder().withoutPadding();
        return HASH_PREFIX + "$" + ITERATIONS + "$" + enc.encodeToString(salt) + "$" + enc.encodeToString(derived);
    }

    static boolean verifyPassword(char[] password, String storedHash) {
        if (password == null || storedHash == null || storedHash.isBlank()) {
            return false;
        }
        String[] parts = storedHash.split("\\$");
        if (parts.length != 4 || !HASH_PREFIX.equals(parts[0])) {
            return false;
        }
        try {
            int iterations = Integer.parseInt(parts[1]);
            if (iterations < 10_000) return false;
            Base64.Decoder dec = Base64.getDecoder();
            byte[] salt = dec.decode(parts[2]);
            byte[] expected = dec.decode(parts[3]);
            byte[] actual = pbkdf2(password, salt, iterations, expected.length * 8);
            boolean match = MessageDigest.isEqual(expected, actual);
            Arrays.fill(actual, (byte) 0);
            return match;
        } catch (IllegalArgumentException ex) {
            return false;
        }
    }

    static String validateNewPassword(char[] password) {
        if (password == null || password.length < MIN_PASSWORD_LENGTH) {
            return "Password must be at least " + MIN_PASSWORD_LENGTH + " characters.";
        }
        boolean allWhitespace = true;
        for (char c : password) {
            if (!Character.isWhitespace(c)) {
                allWhitespace = false;
                break;
            }
        }
        if (allWhitespace) {
            return "Password cannot be blank.";
        }
        return null;
    }

    static String suggestUsername(String fullName) {
        if (fullName == null) return "user";
        String cleaned = fullName.trim().toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", ".")
                .replaceAll("^\\.+|\\.+$", "");
        return cleaned.isEmpty() ? "user" : cleaned;
    }

    private static byte[] pbkdf2(char[] password, byte[] salt, int iterations, int keyBits) {
        PBEKeySpec spec = new PBEKeySpec(password, salt, iterations, keyBits);
        try {
            SecretKeyFactory skf = SecretKeyFactory.getInstance(ALGORITHM);
            return skf.generateSecret(spec).getEncoded();
        } catch (NoSuchAlgorithmException | InvalidKeySpecException e) {
            throw new IllegalStateException("Password hashing unavailable: " + e.getMessage(), e);
        } finally {
            spec.clearPassword();
        }
    }
}

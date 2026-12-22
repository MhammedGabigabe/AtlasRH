package ma.atlasrh.config;

import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PasswordEncoderTest {

    private final PasswordEncoder encoder = new BCryptPasswordEncoder();

    @Test
    void shouldHashPasswordWithBCrypt() {
        String rawPassword = "Password123!";

        String hash = encoder.encode(rawPassword);

        assertNotEquals(rawPassword, hash);
        assertTrue(hash.startsWith("$2"));
        assertTrue(encoder.matches(rawPassword, hash));
    }

    @Test
    void shouldRejectWrongPassword() {
        String hash = encoder.encode("Password123!");

        boolean matches = encoder.matches("autre-mot-de-passe", hash);

        assertFalse(matches);
    }

    @Test
    void shouldGenerateDifferentHashesForSamePassword() {
        String rawPassword = "Password123!";

        String hash1 = encoder.encode(rawPassword);
        String hash2 = encoder.encode(rawPassword);

        assertNotEquals(hash1, hash2);
    }
}
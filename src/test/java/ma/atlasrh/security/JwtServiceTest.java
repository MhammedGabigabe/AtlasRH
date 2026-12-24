package ma.atlasrh.security;

import ma.atlasrh.entity.Employee;
import ma.atlasrh.enums.Role;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;

import java.security.SecureRandom;
import java.time.Duration;
import java.util.Base64;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class JwtServiceTest {

    private static final Duration TTL = Duration.ofMinutes(5);
    private static final String SECRET = Base64.getEncoder().encodeToString(new SecureRandom().generateSeed(32));
    private final JwtService service = new JwtService(SECRET, TTL);

    @ParameterizedTest
    @EnumSource(Role.class)
    void shouldSignOnlyTheRequiredClaimsForEachRole(Role role) {
        Employee employee = new Employee();
        employee.setId(15L);
        employee.setRole(role);
        employee.setEmail("amine@example.org");
        employee.setPassword("hash");

        Jwt jwt = service.decode(service.generateToken(employee));

        assertEquals("HS256", jwt.getHeaders().get("alg"));
        assertEquals(Set.of("iss", "aud", "sub", "role", "iat", "exp"), jwt.getClaims().keySet());
        assertEquals("atlasrh", jwt.getClaimAsString("iss"));
        assertEquals(List.of("atlasrh-api"), jwt.getAudience());
        assertEquals("15", jwt.getSubject());
        assertEquals(role.name(), jwt.getClaimAsString("role"));
        assertEquals(TTL, Duration.between(jwt.getIssuedAt(), jwt.getExpiresAt()));
    }

    @Test
    void shouldRequireEmployeeIdAndRoleBeforeIssuingToken() {
        Employee employee = new Employee();
        assertThrows(IllegalArgumentException.class, () -> service.generateToken(employee));
        employee.setId(0L);
        assertThrows(IllegalArgumentException.class, () -> service.generateToken(employee));
        employee.setId(15L);
        assertThrows(IllegalArgumentException.class, () -> service.generateToken(employee));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "abc", "a.b.c", "a.b.c.d", "eyJhbGciOiJub25lIn0.e30."})
    void shouldRejectMissingMalformedOrUnsignedToken(String token) {
        assertThrows(BadJwtException.class, () -> service.decode(token));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "not-base64!", "dG9vLXNob3J0"})
    void shouldRejectMissingMalformedOrShortKey(String secret) {
        assertThrows(IllegalArgumentException.class, () -> new JwtService(secret, TTL));
    }

    @ParameterizedTest
    @ValueSource(longs = {-1000, 0, 500, 1500})
    void shouldRequirePositiveWholeSeconds(long milliseconds) {
        assertThrows(IllegalArgumentException.class, () -> new JwtService(SECRET, Duration.ofMillis(milliseconds)));
    }
}

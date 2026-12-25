package ma.atlasrh.integration;

import ma.atlasrh.AtlasrhApplication;
import ma.atlasrh.entity.Employee;
import ma.atlasrh.enums.Role;
import ma.atlasrh.security.JwtService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import javax.crypto.spec.SecretKeySpec;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.List;

import static org.springframework.http.HttpHeaders.AUTHORIZATION;
import static org.springframework.http.HttpHeaders.WWW_AUTHENTICATE;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(classes = AtlasrhApplication.class)
@AutoConfigureMockMvc
@ActiveProfiles("test")
class SecurityConfigIntegrationTest {

    private static final byte[] KEY = new SecureRandom().generateSeed(32);

    @DynamicPropertySource
    static void configureKey(DynamicPropertyRegistry registry) {
        registry.add("atlasrh.jwt.secret", () -> Base64.getEncoder().encodeToString(KEY));
    }

    @Autowired
    MockMvc mvc;

    @Autowired
    JwtService jwtService;

    @Test
    void shouldRejectNonAdminRoleForProtectedController() throws Exception {
        Employee employee = new Employee();
        employee.setId(15L);
        employee.setRole(Role.MANAGER);
        String token = jwtService.generateToken(employee);

        mvc.perform(get("/api/departments").header(AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
        mvc.perform(get("/api/departments")).andExpect(status().isUnauthorized());
    }

    @Test
    void shouldAllowAdminRoleForProtectedController() throws Exception {
        Employee employee = new Employee();
        employee.setId(16L);
        employee.setRole(Role.ADMIN);
        String token = jwtService.generateToken(employee);

        mvc.perform(get("/api/departments").header(AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(authenticated().withAuthenticationName("16").withRoles("ADMIN"));
    }

    @ParameterizedTest
    @ValueSource(strings = { "Bearer", "Bearer ", "Bearer invalid", "Bearer a.b.c", "Bearer a b" })
    void shouldRejectMalformedAuthorization(String authorization) throws Exception {
        expectUnauthorized(authorization);
    }

    @Test
    void shouldRejectWrongSigningKey() throws Exception {
        expectUnauthorized("Bearer " + sign(validClaims(), new SecureRandom().generateSeed(32)));
    }

    @Test
    void shouldRejectMalformedOrModifiedToken() throws Exception {
        String token = sign(validClaims(), KEY);
        String other = sign(validClaims().claim("role", "RH"), KEY);
        String modified = other.substring(0, other.lastIndexOf('.')) + token.substring(token.lastIndexOf('.'));

        expectUnauthorized("Bearer " + token + "=");
        expectUnauthorized("Bearer " + modified);
    }

    @Test
    void shouldRejectRecentlyExpiredToken() throws Exception {
        expectUnauthorized("Bearer " + sign(validClaims().expiresAt(Instant.now().minusSeconds(1)), KEY));
    }

    @ParameterizedTest
    @ValueSource(strings = { "sub", "role", "iat", "exp", "iss", "aud" })
    void shouldRejectMissingRequiredClaim(String claim) throws Exception {
        expectUnauthorized("Bearer " + sign(validClaims().claims(values -> values.remove(claim)), KEY));
    }

    @Test
    void shouldRejectInvalidClaimsEvenWithCorrectSignature() throws Exception {
        expectUnauthorized("Bearer " + sign(validClaims().subject("abc"), KEY));
        expectUnauthorized("Bearer " + sign(validClaims().subject("0"), KEY));
        expectUnauthorized("Bearer " + sign(validClaims().subject("015"), KEY));
        expectUnauthorized("Bearer " + sign(validClaims().claim("role", "UNKNOWN"), KEY));
        expectUnauthorized("Bearer " + sign(validClaims().claim("role", List.of("RH")), KEY));
        expectUnauthorized("Bearer " + sign(validClaims().issuer("another-issuer"), KEY));
        expectUnauthorized("Bearer " + sign(validClaims().audience(List.of("another-api")), KEY));
        expectUnauthorized("Bearer " + sign(validClaims().issuedAt(Instant.now().plusSeconds(60)), KEY));
    }

    private JwtClaimsSet.Builder validClaims() {
        Instant now = Instant.now();
        return JwtClaimsSet.builder().issuer("atlasrh").audience(List.of("atlasrh-api"))
                .subject("15").claim("role", "MANAGER")
                .issuedAt(now.minusSeconds(120)).expiresAt(now.plusSeconds(120));
    }

    private String sign(JwtClaimsSet.Builder claims, byte[] key) {
        var encoder = NimbusJwtEncoder.withSecretKey(new SecretKeySpec(key, "HmacSHA256"))
                .algorithm(MacAlgorithm.HS256).build();
        var header = JwsHeader.with(MacAlgorithm.HS256).type("JWT").build();
        return encoder.encode(JwtEncoderParameters.from(header, claims.build())).getTokenValue();
    }

    private void expectUnauthorized(String authorization) throws Exception {
        mvc.perform(get("/api/departments").header(AUTHORIZATION, authorization))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string(WWW_AUTHENTICATE, "Bearer"))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.error").value("Unauthorized"))
                .andExpect(jsonPath("$.path").value("/api/departments"));
    }

    @Test
    void shouldReturn401JsonWhenNoTokenOnProtectedEndpoint() throws Exception {
        mvc.perform(get("/api/departments"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.error").value("Unauthorized"))
                .andExpect(jsonPath("$.path").value("/api/departments"));
    }

    @Test
    void shouldReturn401AndNotCsrf403WhenPostWithoutToken() throws Exception {
        mvc.perform(post("/api/departments")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Test\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void shouldAllowSwaggerApiDocsWithoutToken() throws Exception {
        mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk());
    }
}

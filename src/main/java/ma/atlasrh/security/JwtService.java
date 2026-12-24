package ma.atlasrh.security;

import ma.atlasrh.entity.Employee;
import ma.atlasrh.enums.Role;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtAudienceValidator;
import org.springframework.security.oauth2.jwt.JwtClaimNames;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwtIssuerValidator;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.MappedJwtClaimSetConverter;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

@Service
public class JwtService implements JwtDecoder {

    public static final String ROLE_CLAIM = "role";
    private static final String ISSUER = "atlasrh";
    private static final String AUDIENCE = "atlasrh-api";
    private static final MacAlgorithm ALGORITHM = MacAlgorithm.HS256;
    private static final Pattern COMPACT_JWS = Pattern.compile("[A-Za-z0-9_-]+\\.[A-Za-z0-9_-]+\\.[A-Za-z0-9_-]+");

    private final JwtEncoder encoder;
    private final JwtDecoder decoder;
    private final Duration ttl;

    public JwtService(@Value("${atlasrh.jwt.secret}") String secret,
                      @Value("${atlasrh.jwt.ttl}") Duration ttl) {
        byte[] bytes = Base64.getDecoder().decode(secret);
        if (bytes.length < 32) {
            throw new IllegalArgumentException("JWT_SECRET_BASE64 doit contenir au moins 32 octets après décodage.");
        }
        if (ttl.getSeconds() < 1 || ttl.getNano() != 0) {
            throw new IllegalArgumentException("JWT_TTL doit représenter un nombre entier et positif de secondes.");
        }
        SecretKey key = new SecretKeySpec(bytes, "HmacSHA256");
        this.encoder = NimbusJwtEncoder.withSecretKey(key).algorithm(ALGORITHM).build();
        this.decoder = createDecoder(key);
        this.ttl = ttl;
    }

    private static JwtDecoder createDecoder(SecretKey key) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(key).macAlgorithm(ALGORITHM).build();
        JwtTimestampValidator timestamps = new JwtTimestampValidator(Duration.ZERO);
        timestamps.setAllowEmptyExpiryClaim(false);
        decoder.setJwtValidator(JwtValidators.createDefaultWithValidators(List.of(timestamps,
                new JwtIssuerValidator(ISSUER), new JwtAudienceValidator(AUDIENCE))));

        MappedJwtClaimSetConverter converter = MappedJwtClaimSetConverter.withDefaults(Map.of());
        decoder.setClaimSetConverter(claims -> {
            if (claims.get(JwtClaimNames.IAT) == null) {
                throw new BadJwtException("Date d'émission manquante.");
            }
            return converter.convert(claims);
        });
        return decoder;
    }

    public String generateToken(Employee employee) {
        if (employee.getId() == null || employee.getId() <= 0 || employee.getRole() == null) {
            throw new IllegalArgumentException("Identifiant et rôle de l'employé requis.");
        }
        Instant now = Instant.now().truncatedTo(ChronoUnit.SECONDS);
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(ISSUER)
                .audience(List.of(AUDIENCE))
                .subject(employee.getId().toString())
                .claim(ROLE_CLAIM, employee.getRole().name())
                .issuedAt(now)
                .expiresAt(now.plus(ttl))
                .build();
        JwsHeader header = JwsHeader.with(ALGORITHM).type("JWT").build();
        return encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }

    @Override
    public Jwt decode(String token) {
        if (token == null || !COMPACT_JWS.matcher(token).matches()) {
            throw new BadJwtException("Jeton manquant ou mal formé.");
        }
        Jwt jwt = decoder.decode(token);
        if (jwt.getIssuedAt().isAfter(Instant.now()) || !isEmployeeId(jwt.getSubject())) {
            throw new BadJwtException("Date d'émission ou identifiant invalide.");
        }
        Object role = jwt.getClaims().get(ROLE_CLAIM);
        if (Arrays.stream(Role.values()).noneMatch(value -> value.name().equals(role))) {
            throw new BadJwtException("Rôle invalide.");
        }
        return jwt;
    }

    private static boolean isEmployeeId(String subject) {
        try {
            long id = Long.parseLong(subject);
            return id > 0 && Long.toString(id).equals(subject);
        } catch (NumberFormatException ex) {
            return false;
        }
    }
}

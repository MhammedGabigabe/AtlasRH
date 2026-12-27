package ma.atlasrh.security;

import ma.atlasrh.enums.Role;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;

/** Identité de la requête courante, établie par le filtre JWT. */
@Component
public class CurrentEmployee {

    public Long id() {
        return Long.valueOf(authentication().getToken().getSubject());
    }

    public boolean hasRole(Role role) {
        return authentication().getAuthorities().contains(new SimpleGrantedAuthority("ROLE_" + role.name()));
    }

    private JwtAuthenticationToken authentication() {
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication instanceof JwtAuthenticationToken jwt && jwt.isAuthenticated()) {
            return jwt;
        }
        throw new AuthenticationCredentialsNotFoundException("Authentification JWT requise.");
    }
}

package ma.atlasrh.dto.response;

import ma.atlasrh.enums.Role;

public record RegisterResponse(Long id, String matricule, String firstName, String lastName,
                               String email, Role role) {
}

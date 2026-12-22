package ma.atlasrh.dto.request;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.*;
import java.time.LocalDate;
import java.util.Locale;

public record RegisterRequest(
        @NotBlank @Size(max = 20) String matricule,
        @NotBlank @Size(max = 100) String lastName,
        @NotBlank @Size(max = 100) String firstName,
        @NotBlank @Email @Size(max = 150) String email,
        @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
        @NotBlank @Size(min = 12, max = 72)
        @Pattern(regexp = "(?s)(?=.*\\p{L})(?=.*\\p{N}).*",
                message = "Le mot de passe doit contenir une lettre et un chiffre.")
        String password,
        @NotBlank @Size(max = 100) String position,
        @NotNull LocalDate hireDate,
        @NotNull @Positive Long departmentId,
        @Null(message = "Le rôle est attribué automatiquement.") String role
) {
    public RegisterRequest {
        if (email != null) {
            email = email.strip().toLowerCase(Locale.ROOT);
        }
    }

    @Override
    public String toString() {
        return "RegisterRequest[matricule=" + matricule + "]";
    }
}

package ma.atlasrh.controller;

import ma.atlasrh.config.SecurityConfig;
import ma.atlasrh.dto.request.LoginRequest;
import ma.atlasrh.dto.request.RegisterRequest;
import ma.atlasrh.dto.response.LoginResponse;
import ma.atlasrh.dto.response.RegisterResponse;
import ma.atlasrh.enums.Role;
import ma.atlasrh.exception.DuplicateResourceException;
import ma.atlasrh.security.JsonAuthenticationEntryPoint;
import ma.atlasrh.service.AuthService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.mockito.Mockito.*;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.containsString;

@WebMvcTest(AuthController.class)
@Import({SecurityConfig.class, JsonAuthenticationEntryPoint.class})
class AuthControllerTest {
    @Autowired MockMvc mvc;
    @MockitoBean AuthService service;
    @MockitoBean JwtDecoder jwtDecoder;

    @Test
    void loginReturnsOnlyTokenAndType() throws Exception {
        when(service.login(new LoginRequest("aya@example.org", "example")))
                .thenReturn(new LoginResponse("jwt", "Bearer"));
        mvc.perform(post("/api/auth/login").contentType("application/json")
                        .content("""
                                {"email":" AYA@example.org ","password":"example"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").value("jwt"))
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.password").doesNotExist())
                .andExpect(jsonPath("$.hash").doesNotExist())
                .andExpect(content().string(not(containsString("example"))));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{\"email\":\"invalid\",\"password\":\"example\"}",
            "{\"email\":\"aya@example.org\"}",
            "{\"password\":\"example\"}",
            "{\"email\":\"aya@example.org\",\"password\":\"   \"}"
    })
    void rejectsInvalidLogin(String body) throws Exception {
        mvc.perform(post("/api/auth/login").contentType("application/json").content(body))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @ParameterizedTest
    @ValueSource(strings = {"unknown@example.org", "aya@example.org"})
    void hidesReasonForLoginFailure(String email) throws Exception {
        when(service.login(any())).thenThrow(new BadCredentialsException("internal detail"));
        mvc.perform(post("/api/auth/login").contentType("application/json")
                        .content("""
                                {"email":"%s","password":"incorrect"}
                                """.formatted(email)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Identifiants incorrects."))
                .andExpect(jsonPath("$.token").doesNotExist());
    }

    private static final String BODY = """
            {"matricule":"AV41-A","lastName":"Test","firstName":"Aya",
             "email":"Aya41@example.org","password":"Inscription41!",
             "position":"Dev","hireDate":"2026-01-01","departmentId":1}
            """;

    @Test
    void createsEmployeeWithoutExposingCredentials() throws Exception {
        when(service.register(any(RegisterRequest.class))).thenReturn(
                new RegisterResponse(41L, "AV41-A", "Aya", "Test", "aya41@example.org", Role.EMPLOYEE));
        mvc.perform(post("/api/auth/register").contentType("application/json").content(BODY))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(41))
                .andExpect(jsonPath("$.password").doesNotExist())
                .andExpect(content().string(not(containsString("Inscription41!"))));
    }

    private void invalid(String body) throws Exception {
        mvc.perform(post("/api/auth/register").contentType("application/json").content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.password").doesNotExist());
        verifyNoInteractions(service);
    }

    @Test
    void rejectsMissingFields() throws Exception {
        invalid("{}");
    }

    @Test
    void rejectsInvalidEmail() throws Exception {
        invalid(BODY.replace("Aya41@example.org", "invalid"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"Ab1", "abcdefghijklm", "123456789012"})
    void rejectsWeakPassword(String password) throws Exception {
        invalid(BODY.replace("Inscription41!", password));
    }

    @ParameterizedTest
    @ValueSource(strings = {"RH", "MANAGER", "ADMIN"})
    void rejectsRoleAssignment(String role) throws Exception {
        invalid(BODY.replace("{", "{\"role\":\"" + role + "\","));
    }

    @Test
    void returnsConflictForDuplicateEmail() throws Exception {
        when(service.register(any())).thenThrow(new DuplicateResourceException("Email déjà utilisé"));
        mvc.perform(post("/api/auth/register").contentType("application/json").content(BODY))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));
    }
}

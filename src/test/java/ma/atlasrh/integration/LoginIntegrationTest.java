package ma.atlasrh.integration;

import ma.atlasrh.repository.EmployeeRepository;
import ma.atlasrh.security.JwtService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class LoginIntegrationTest {
    @Autowired
    MockMvc mvc;
    @Autowired
    JwtService jwtService;
    @Autowired
    EmployeeRepository employees;
    @Autowired
    ObjectMapper json;

    @BeforeEach
    void register() throws Exception {
        mvc.perform(post("/api/auth/register").contentType("application/json").content("""
                {"matricule":"AV10-A","lastName":"Test","firstName":"Aya",
                 "email":"Aya10@example.org","password":"Inscription10!",
                 "position":"Dev","hireDate":"2026-01-01","departmentId":1}
                """)).andExpect(status().isCreated());
    }

    private ResultActions login(String email, String password) throws Exception {
        return mvc.perform(post("/api/auth/login").contentType("application/json").content("""
                {"email":"%s","password":"%s"}
                """.formatted(email, password)));
    }

    @Test
    void issuedTokenAuthenticatesProtectedRequest() throws Exception {
        var employee = employees.findByEmailIgnoreCase("aya10@example.org").orElseThrow();
        String body = login(" AYA10@example.org ", "Inscription10!")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andReturn().getResponse().getContentAsString();
        assertFalse(body.contains(employee.getPassword()));
        assertFalse(body.contains("Inscription10!"));
        var response = json.readTree(body);
        assertEquals(2, response.size());
        String token = response.get("token").asString();
        var jwt = jwtService.decode(token);
        assertEquals(employee.getId().toString(), jwt.getSubject());
        assertEquals("EMPLOYEE", jwt.getClaimAsString(JwtService.ROLE_CLAIM));
        mvc.perform(get("/api/departments")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/departments").header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
    }

    @Test
    void rejectsBothInvalidCredentialsWithSameMessage() throws Exception {
        for (String email : new String[] { "aya10@example.org", "unknown@example.org" }) {
            login(email, "incorrect").andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.message").value("Identifiants incorrects."))
                    .andExpect(jsonPath("$.token").doesNotExist());
        }
    }
}

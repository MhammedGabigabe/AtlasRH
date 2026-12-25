package ma.atlasrh.integration;

import ma.atlasrh.entity.Employee;
import ma.atlasrh.enums.Role;
import ma.atlasrh.repository.EmployeeRepository;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class RegisterIntegrationTest {
        @Autowired
        MockMvc mvc;
        @Autowired
        EmployeeRepository employees;
        @Autowired
        PasswordEncoder encoder;
        @Autowired
        JdbcTemplate jdbc;

        private static final String BODY = """
                        {"matricule":"AV41-A","lastName":"Test","firstName":"Aya",
                         "email":"Aya41@example.org","password":"Inscription41!",
                         "position":"Dev","hireDate":"2026-01-01","departmentId":1}
                        """;

        @Test
        void registersAnonymouslyAndRejectsDuplicateIgnoringCase() throws Exception {
                long before = employees.count();
                String json = mvc.perform(post("/api/auth/register").contentType("application/json").content(BODY))
                                .andExpect(status().isCreated())
                                .andExpect(jsonPath("$.role").value("EMPLOYEE"))
                                .andExpect(jsonPath("$.password").doesNotExist())
                                .andReturn().getResponse().getContentAsString();

                Long id = jdbc.queryForObject("select id from employee where email = ?", Long.class,
                                "aya41@example.org");
                Employee saved = employees.findById(id).orElseThrow();
                assertEquals(Role.EMPLOYEE, saved.getRole());
                String hash = jdbc.queryForObject("select password from employee where id = ?", String.class, id);
                assertTrue(hash.startsWith("$2"));
                assertTrue(encoder.matches("Inscription41!", hash));
                assertFalse(json.contains(hash));
                assertFalse(json.contains("Inscription41!"));

                String duplicate = BODY.replace("AV41-A", "AV41-B").replace("Aya41", "AYA41");
                mvc.perform(post("/api/auth/register").contentType("application/json").content(duplicate))
                                .andExpect(status().isConflict());
                assertEquals(before + 1, employees.count());
        }

        @Test
        void databaseEnforcesUniqueEmailIndependentlyOfService() {
                String sql = """
                                insert into employee (matricule, last_name, first_name, email, password, role,
                                                      position, hire_date, department_id)
                                values (?, 'Test', 'Aya', 'unique41@example.org', ?, 'EMPLOYEE', 'Dev', CURRENT_DATE, 1)
                                """;
                String hash = encoder.encode("Inscription41!");
                jdbc.update(sql, "AV41-C", hash);
                assertThrows(DataIntegrityViolationException.class, () -> jdbc.update(sql, "AV41-D", hash));
        }
}

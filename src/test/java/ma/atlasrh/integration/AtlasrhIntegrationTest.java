package ma.atlasrh.integration;

import ma.atlasrh.AtlasrhApplication;
import ma.atlasrh.entity.Employee;
import ma.atlasrh.enums.Role;
import ma.atlasrh.repository.EmployeeRepository;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;

import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(classes = AtlasrhApplication.class)
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AtlasrhIntegrationTest {
        @Autowired
        MockMvc mvc;
        @Autowired
        EmployeeRepository employees;

        private String register(String matricule, String email, String password) throws Exception {
                mvc.perform(post("/api/auth/register").contentType("application/json").content("""
                                {"matricule":"%s","lastName":"Integration","firstName":"Test",
                                 "email":"%s","password":"%s","position":"Dev",
                                 "hireDate":"2026-01-01","departmentId":1}
                                """.formatted(matricule, email, password)))
                                .andExpect(status().isCreated());
                return email;
        }

        private String login(String email, String password) throws Exception {
                String response = mvc.perform(post("/api/auth/login").contentType("application/json").content("""
                                {"email":"%s","password":"%s"}
                                """.formatted(email, password)))
                                .andExpect(status().isOk())
                                .andReturn().getResponse().getContentAsString();
                return com.jayway.jsonpath.JsonPath.read(response, "$.token");
        }

        @Test
        void shouldCreateEmployeeLeaveRequestApproveAndReadBalance() throws Exception {
                String suffix = UUID.randomUUID().toString().substring(0, 8);
                String employeeEmail = "employee-" + suffix + "@test.ma";
                String managerEmail = "manager-" + suffix + "@test.ma";
                String password = "Integration41!";
                register("IT-EMP-" + suffix, employeeEmail, password);
                register("IT-MGR-" + suffix, managerEmail, password);

                Employee employee = employees.findByEmailIgnoreCase(employeeEmail).orElseThrow();
                Employee manager = employees.findByEmailIgnoreCase(managerEmail).orElseThrow();
                manager.setRole(Role.MANAGER);
                employee.setManager(manager);
                employees.saveAndFlush(manager);
                employees.saveAndFlush(employee);

                String employeeToken = login(employeeEmail, password);
                String managerToken = login(managerEmail, password);
                String leave = mvc.perform(post("/api/leave-requests")
                                .header("Authorization", "Bearer " + employeeToken)
                                .contentType("application/json")
                                .content("{\"leaveTypeId\":1,\"startDate\":\"2026-12-07\",\"endDate\":\"2026-12-11\",\"reason\":\"Repos\"}"))
                                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
                Number leaveIdValue = com.jayway.jsonpath.JsonPath.read(leave, "$.id");
                long leaveId = leaveIdValue.longValue();
                mvc.perform(patch("/api/leave-requests/" + leaveId + "/approve")
                                .header("Authorization", "Bearer " + managerToken)
                                .contentType("application/json").content("{\"managerComment\":\"Accord\"}"))
                                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("APPROUVEE"));
                mvc.perform(get("/api/leave-balances/me")
                                .header("Authorization", "Bearer " + employeeToken)
                                .header("X-Employee-Id", employee.getId()))
                                .andExpect(status().isOk()).andExpect(jsonPath("$[0].usedDays").value(5));
        }

        @Test
        void shouldRefuseDepartmentDeletionWhenEmployeesExist() throws Exception {
                String suffix = UUID.randomUUID().toString().substring(0, 8);
                String email = register("IT-DEL-" + suffix, "delete-" + suffix + "@test.ma", "Integration41!");
                Employee employee = employees.findByEmailIgnoreCase(email).orElseThrow();
                employee.setRole(Role.ADMIN);
                employees.saveAndFlush(employee);
                String token = login(email, "Integration41!");
                mvc.perform(delete("/api/departments/1").header("Authorization", "Bearer " + token))
                                .andExpect(status().isConflict())
                                .andExpect(jsonPath("$.status").value(409));
        }

        @Test
        void shouldRejectDuplicateEmailAcrossAllLayers() throws Exception {
                String suffix = UUID.randomUUID().toString().substring(0, 8);
                String email = "duplicate-" + suffix + "@test.ma";
                register("IT-DUP-" + suffix, email, "Integration41!");
                mvc.perform(post("/api/auth/register").contentType("application/json").content("""
                                {"matricule":"IT-D2-%s","lastName":"Duplicate","firstName":"Test",
                                 "email":"%s","password":"Integration41!","position":"Dev",
                                 "hireDate":"2026-01-01","departmentId":1}
                                """.formatted(suffix, email)))
                                .andExpect(status().isConflict())
                                .andExpect(jsonPath("$.status").value(409));
        }
}

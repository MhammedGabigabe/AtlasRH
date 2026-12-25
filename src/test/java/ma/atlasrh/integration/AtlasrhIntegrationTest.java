package ma.atlasrh.integration;

import ma.atlasrh.AtlasrhApplication;

import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(classes = AtlasrhApplication.class)
@AutoConfigureMockMvc(addFilters = false)
@ActiveProfiles("test")
class AtlasrhIntegrationTest {
        @Autowired
        MockMvc mvc;

        @Test
        @Disabled
        void shouldCreateEmployeeLeaveRequestApproveAndReadBalance() throws Exception {
                String employee = mvc.perform(post("/api/employees").contentType("application/json").content(
                                "{\"matricule\":\"IT-EMP-1\",\"lastName\":\"Integration\",\"firstName\":\"Test\",\"email\":\"integration1@test.ma\",\"position\":\"Dev\",\"hireDate\":\"2020-01-01\",\"departmentId\":1,\"managerId\":1}"))
                                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
                Number employeeIdValue = com.jayway.jsonpath.JsonPath.read(employee, "$.id");
                long employeeId = employeeIdValue.longValue();
                String leave = mvc.perform(post("/api/leave-requests").header("X-Employee-Id", employeeId)
                                .contentType("application/json")
                                .content("{\"leaveTypeId\":1,\"startDate\":\"2026-12-07\",\"endDate\":\"2026-12-11\",\"reason\":\"Repos\"}"))
                                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
                Number leaveIdValue = com.jayway.jsonpath.JsonPath.read(leave, "$.id");
                long leaveId = leaveIdValue.longValue();
                mvc.perform(patch("/api/leave-requests/" + leaveId + "/approve").header("X-Employee-Id", 1)
                                .contentType("application/json").content("{\"managerComment\":\"Accord\"}"))
                                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("APPROUVEE"));
                mvc.perform(get("/api/leave-balances/me").header("X-Employee-Id", employeeId))
                                .andExpect(status().isOk()).andExpect(jsonPath("$[0].usedDays").value(5));
        }

        @Test

        @Disabled
        void shouldRefuseDepartmentDeletionWhenEmployeesExist() throws Exception {
                mvc.perform(delete("/api/departments/1")).andExpect(status().isConflict())
                                .andExpect(jsonPath("$.status").value(409));
        }

        @Test
        @Disabled
        void shouldRejectDuplicateEmailAcrossAllLayers() throws Exception {
                mvc.perform(post("/api/employees").contentType("application/json").content(
                                "{\"matricule\":\"IT-EMP-2\",\"lastName\":\"Duplicate\",\"firstName\":\"Test\",\"email\":\"yassine.elamrani@atlasrh.ma\",\"position\":\"Dev\",\"hireDate\":\"2020-01-01\",\"departmentId\":1}"))
                                .andExpect(status().isConflict()).andExpect(jsonPath("$.status").value(409));
        }
}

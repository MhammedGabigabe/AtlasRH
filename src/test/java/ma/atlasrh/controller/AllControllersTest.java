package ma.atlasrh.controller;

import ma.atlasrh.service.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.util.List;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest({DepartmentController.class, ContractController.class, LeaveRequestController.class, LeaveBalanceController.class})
@AutoConfigureMockMvc(addFilters = false)
class AllControllersTest {
    @Autowired MockMvc mvc;
    @MockitoBean DepartmentService departments;
    @MockitoBean ContractService contracts;
    @MockitoBean LeaveRequestService requests;
    @MockitoBean LeaveBalanceService balances;

    private static RequestPostProcessor rhJwt() {
        return request -> {
            Jwt jwt = Jwt.withTokenValue("test-token")
                    .header("alg", "none")
                    .subject("1")
                    .build();
            SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(
                    jwt,
                    List.of(new SimpleGrantedAuthority("ROLE_RH"))));
            return request;
        };
    }

    @Test void shouldExposeDepartmentCrudRoutes() throws Exception {
        mvc.perform(get("/api/departments/1")).andExpect(status().isOk());
        mvc.perform(get("/api/departments")).andExpect(status().isOk());
        mvc.perform(post("/api/departments").contentType("application/json").content("{\"name\":\"IT\"}")).andExpect(status().isCreated());
        mvc.perform(put("/api/departments/1").contentType("application/json").content("{\"name\":\"IT\"}")).andExpect(status().isOk());
        mvc.perform(delete("/api/departments/1")).andExpect(status().isOk());
    }

    @Test void shouldExposeContractRoutes() throws Exception {
        mvc.perform(post("/api/employees/1/contracts").with(rhJwt()).contentType("application/json").content("{\"type\":\"CDI\",\"startDate\":\"2026-01-01\",\"grossSalary\":1000}"))
                .andExpect(status().isCreated());
        mvc.perform(get("/api/employees/1/contracts").with(rhJwt())).andExpect(status().isOk());
        mvc.perform(put("/api/contracts/1/terminate").with(rhJwt())).andExpect(status().isOk());
    }

    @Test void shouldExposeLeaveWorkflowRoutes() throws Exception {
        mvc.perform(post("/api/leave-requests").header("X-Employee-Id", 1).contentType("application/json").content("{\"leaveTypeId\":1,\"startDate\":\"2026-12-07\",\"endDate\":\"2026-12-08\"}")).andExpect(status().isCreated());
        mvc.perform(get("/api/leave-requests/me").header("X-Employee-Id", 1)).andExpect(status().isOk());
        mvc.perform(get("/api/leave-requests/team/pending").header("X-Employee-Id", 1)).andExpect(status().isOk());
        mvc.perform(patch("/api/leave-requests/1/cancel").header("X-Employee-Id", 1)).andExpect(status().isOk());
        mvc.perform(patch("/api/leave-requests/1/approve").header("X-Employee-Id", 1)).andExpect(status().isOk());
        mvc.perform(patch("/api/leave-requests/1/reject").header("X-Employee-Id", 1).contentType("application/json").content("{\"comment\":\"Non\"}")).andExpect(status().isOk());
        mvc.perform(get("/api/leave-balances/me").header("X-Employee-Id", 1)).andExpect(status().isOk());
    }
}

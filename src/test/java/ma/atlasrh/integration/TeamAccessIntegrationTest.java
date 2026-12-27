package ma.atlasrh.integration;

import jakarta.persistence.EntityManager;
import ma.atlasrh.entity.Department;
import ma.atlasrh.entity.Employee;
import ma.atlasrh.entity.LeaveRequest;
import ma.atlasrh.entity.LeaveType;
import ma.atlasrh.enums.LeaveRequestStatus;
import ma.atlasrh.enums.Role;
import ma.atlasrh.security.JwtService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.HttpHeaders.AUTHORIZATION;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class TeamAccessIntegrationTest {

    @Autowired MockMvc mvc;
    @Autowired EntityManager em;
    @Autowired JwtService jwt;

    private Employee manager;
    private Employee otherManager;
    private Employee member;
    private Employee colleague;
    private Employee outsider;
    private Employee rh;

    @BeforeEach
    void createTeams() {
        manager = employee("LeadA", Role.MANAGER, null, 1L);
        otherManager = employee("LeadB", Role.MANAGER, null, 1L);
        member = employee("TeamAlice", Role.EMPLOYEE, manager, 1L);
        colleague = employee("TeamBob", Role.EMPLOYEE, manager, 2L);
        outsider = employee("TeamZoe", Role.EMPLOYEE, otherManager, 1L);
        rh = employee("HumanResources", Role.RH, null, 1L);
    }

    @Test
    void missingAuthenticationReturns401EvenWithAnEmployeeHeader() throws Exception {
        mvc.perform(get("/api/employees/{id}", member.getId()).header("X-Employee-Id", member.getId()))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.status").value(401));
        mvc.perform(patch("/api/leave-requests/1/approve").header("X-Employee-Id", manager.getId()))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void employeeCanReadOnlyTheirOwnRecord() throws Exception {
        mvc.perform(get("/api/employees/{id}", member.getId()).header(AUTHORIZATION, bearer(member)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.id").value(member.getId()));
        forbidden(member, get("/api/employees/{id}", colleague.getId())
                .header("X-Employee-Id", colleague.getId()));
        forbidden(member, get("/api/employees"));
        forbidden(member, get("/api/employees/me/team"));
        forbidden(member, get("/api/leave-requests/team/pending"));
    }

    @Test
    void managerCanReadSelfAndDirectReportsOnly() throws Exception {
        mvc.perform(get("/api/employees/{id}", manager.getId()).header(AUTHORIZATION, bearer(manager)))
                .andExpect(status().isOk());
        mvc.perform(get("/api/employees/{id}", colleague.getId()).header(AUTHORIZATION, bearer(manager)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.id").value(colleague.getId()));
        forbidden(manager, get("/api/employees/{id}", outsider.getId())
                .header("X-Employee-Id", otherManager.getId()));
        forbidden(manager, get("/api/employees/{id}", otherManager.getId()));
        forbidden(manager, get("/api/employees/{id}/contracts", member.getId()));
    }

    @Test
    void clientCannotChooseWhoseProfileToEditOrWhoseTeamToList() throws Exception {
        String url = "/api/employees/" + member.getId();
        mvc.perform(put(url)).andExpect(status().isUnauthorized());
        forbidden(manager, put(url).contentType(APPLICATION_JSON).content("""
                {"lastName":"Changed","firstName":"Alice","email":"changed@example.org"}
                """));
        forbidden(outsider, put(url));
        forbidden(manager, get("/api/employees/{id}/team", otherManager.getId()));
        assertThat(member.getLastName()).isEqualTo("TeamAlice");
    }

    @Test
    void managerCannotApproveTheirOwnRequestOrOneFromAnIndirectReport() throws Exception {
        otherManager.setManager(manager);
        forbidden(manager, patch("/api/leave-requests/{id}/approve", pending(manager).getId()));
        forbidden(manager, patch("/api/leave-requests/{id}/approve", pending(outsider).getId()));
        forbidden(manager, get("/api/employees/{id}", outsider.getId()));
    }

    @Test
    void departmentAdminDoesNotInheritHrPrivileges() throws Exception {
        Employee admin = employee("Admin", Role.ADMIN, null, 1L);
        forbidden(admin, get("/api/employees"));
        forbidden(admin, get("/api/employees/{id}", member.getId()));
        forbidden(admin, get("/api/leave-requests/me"));
        forbidden(admin, get("/api/employees/{id}/contracts", member.getId()));
    }

    @Test
    void teamFilterAppliesBeforeSearchPaginationAndCount() throws Exception {
        mvc.perform(get("/api/employees").header(AUTHORIZATION, bearer(manager))
                        .param("managerId", otherManager.getId().toString())
                        .param("search", "TEAM").param("size", "1").param("page", "1"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content[0].id").value(colleague.getId()));
        mvc.perform(get("/api/employees").header(AUTHORIZATION, bearer(manager))
                        .param("departmentId", "1"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].id").value(member.getId()));
        mvc.perform(get("/api/employees").header(AUTHORIZATION, bearer(manager)).param("search", "TeamZoe"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(0));
        mvc.perform(get("/api/employees/me/team").header(AUTHORIZATION, bearer(manager))
                        .header("X-Employee-Id", otherManager.getId()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content[*].id").value(org.hamcrest.Matchers.contains(
                        member.getId().intValue(), colleague.getId().intValue())));
    }

    @Test
    void rhHasGlobalEmployeeReadAccessButCannotDecideForManagers() throws Exception {
        mvc.perform(get("/api/employees").param("search", "TeamZoe").header(AUTHORIZATION, bearer(rh)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.content[0].id").value(outsider.getId()));
        mvc.perform(get("/api/employees/{id}", member.getId()).header(AUTHORIZATION, bearer(rh)))
                .andExpect(status().isOk());
        mvc.perform(get("/api/employees/{id}/contracts", member.getId()).header(AUTHORIZATION, bearer(rh)))
                .andExpect(status().isOk());
        forbidden(rh, patch("/api/leave-requests/{id}/approve", pending(member).getId()));
    }

    @Test
    void profileChangesOnlyTheAuthenticatedEmployeeAndNeverTheirRoleOrTeam() throws Exception {
        mvc.perform(put("/api/employees/me").header(AUTHORIZATION, bearer(member))
                        .header("X-Employee-Id", outsider.getId()).contentType(APPLICATION_JSON)
                        .content("""
                                {"id":%d,"managerId":%d,"role":"RH","lastName":"Updated",
                                 "firstName":"Alice","email":"alice-updated@example.org"}
                                """.formatted(outsider.getId(), otherManager.getId())))
                .andExpect(status().isOk()).andExpect(jsonPath("$.id").value(member.getId()));
        em.flush();
        em.clear();
        Employee updated = em.find(Employee.class, member.getId());
        assertThat(updated.getLastName()).isEqualTo("Updated");
        assertThat(updated.getManager().getId()).isEqualTo(manager.getId());
        assertThat(updated.getRole()).isEqualTo(Role.EMPLOYEE);
        assertThat(em.find(Employee.class, outsider.getId()).getLastName()).isEqualTo("TeamZoe");
    }

    @Test
    void creationHistoryAndBalanceIgnoreClientSuppliedIdentity() throws Exception {
        pending(outsider);
        LeaveRequest approved = pending(outsider);
        approved.setStatus(LeaveRequestStatus.APPROUVEE);
        String token = bearer(member);
        mvc.perform(post("/api/leave-requests").header(AUTHORIZATION, token)
                        .header("X-Employee-Id", outsider.getId()).contentType(APPLICATION_JSON)
                        .content("""
                                {"employeeId":%d,"leaveTypeId":1,"startDate":"2026-11-02","endDate":"2026-11-02"}
                                """.formatted(outsider.getId())))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.employeeId").value(member.getId()));
        mvc.perform(get("/api/leave-requests/me").header(AUTHORIZATION, token)
                        .param("employeeId", outsider.getId().toString()).param("status", "EN_ATTENTE"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].employeeId").value(member.getId()));
        mvc.perform(get("/api/leave-balances/me").header(AUTHORIZATION, token)
                        .header("X-Employee-Id", outsider.getId()))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].usedDays").value(0));
        mvc.perform(get("/api/leave-balances/me").header(AUTHORIZATION, bearer(outsider)))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].usedDays").value(1));
    }

    @Test
    void onlyTheOwnerCanCancelAndStatusConflictsRemain409() throws Exception {
        LeaveRequest request = pending(member);
        String url = "/api/leave-requests/" + request.getId() + "/cancel";
        forbidden(manager, patch(url));
        forbidden(colleague, patch(url).header("X-Employee-Id", member.getId()));
        assertThat(request.getStatus()).isEqualTo(LeaveRequestStatus.EN_ATTENTE);
        mvc.perform(patch(url).header(AUTHORIZATION, bearer(member)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("ANNULEE"));
        mvc.perform(patch(url).header(AUTHORIZATION, bearer(member))).andExpect(status().isConflict());
        forbidden(outsider, patch(url));
    }

    @Test
    void managerSeesOnlyCurrentDirectReportsPendingRequests() throws Exception {
        pending(member);
        pending(outsider);
        pending(colleague).setStatus(LeaveRequestStatus.REFUSEE);
        pending(manager);
        mvc.perform(get("/api/leave-requests/team/pending").header(AUTHORIZATION, bearer(manager))
                        .header("X-Employee-Id", otherManager.getId()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].employeeId").value(member.getId()));
    }

    @ParameterizedTest
    @ValueSource(strings = {"approve", "reject"})
    void onlyTheCurrentDirectManagerCanDecide(String action) throws Exception {
        LeaveRequest request = pending(member);
        String url = "/api/leave-requests/" + request.getId() + "/" + action;
        String body = action.equals("approve") ? "{}" : "{\"comment\":\"Effectif insuffisant\"}";
        String previousToken = bearer(manager);
        member.setManager(otherManager);
        em.flush();
        em.clear();

        mvc.perform(patch(url).header(AUTHORIZATION, previousToken).header("X-Employee-Id", otherManager.getId())
                        .contentType(APPLICATION_JSON).content(body))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.status").value(403));
        forbidden(member, patch(url).contentType(APPLICATION_JSON).content(body));
        assertThat(em.find(LeaveRequest.class, request.getId()).getStatus()).isEqualTo(LeaveRequestStatus.EN_ATTENTE);
        mvc.perform(patch(url).header(AUTHORIZATION, bearer(otherManager)).contentType(APPLICATION_JSON).content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(action.equals("approve") ? "APPROUVEE" : "REFUSEE"));
    }

    private void forbidden(Employee actor, MockHttpServletRequestBuilder request) throws Exception {
        mvc.perform(request.header(AUTHORIZATION, bearer(actor)))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.status").value(403));
    }

    private String bearer(Employee employee) {
        return "Bearer " + jwt.generateToken(employee);
    }

    private Employee employee(String name, Role role, Employee supervisor, long departmentId) {
        Employee employee = new Employee();
        employee.setMatricule("IT-" + name);
        employee.setFirstName("Test");
        employee.setLastName(name);
        employee.setEmail(name + "@example.org");
        employee.setPassword("unused");
        employee.setRole(role);
        employee.setDepartment(em.getReference(Department.class, departmentId));
        employee.setPosition("Test");
        employee.setHireDate(LocalDate.of(2020, 1, 1));
        employee.setManager(supervisor);
        em.persist(employee);
        return employee;
    }

    private LeaveRequest pending(Employee employee) {
        LeaveRequest request = new LeaveRequest();
        request.setEmployee(employee);
        request.setLeaveType(em.getReference(LeaveType.class, 1L));
        request.setStartDate(LocalDate.now());
        request.setEndDate(LocalDate.now());
        request.setNumberOfDays(1);
        request.setStatus(LeaveRequestStatus.EN_ATTENTE);
        em.persist(request);
        return request;
    }
}

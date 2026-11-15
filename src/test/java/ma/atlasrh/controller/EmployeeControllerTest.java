package ma.atlasrh.controller;

import ma.atlasrh.dto.request.EmployeeRequest;
import ma.atlasrh.dto.response.EmployeeResponse;
import ma.atlasrh.service.EmployeeService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.doThrow;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(EmployeeController.class)
class EmployeeControllerTest {
    @Autowired MockMvc mvc;
    @MockitoBean EmployeeService service;

    @Test void shouldReturnCreatedEmployeeAsJson() throws Exception {
        EmployeeRequest request = new EmployeeRequest("E1", "Nom", "Prenom", "e@test.ma", "Dev", LocalDate.of(2020, 1, 1), 1L, null);
        when(service.create(any())).thenReturn(new EmployeeResponse(1L, "E1", "Nom", "Prenom", "e@test.ma", "Dev", LocalDate.of(2020, 1, 1), 1L, "IT", null));
        mvc.perform(post("/api/employees").contentType("application/json").content("{\"matricule\":\"E1\",\"lastName\":\"Nom\",\"firstName\":\"Prenom\",\"email\":\"e@test.ma\",\"position\":\"Dev\",\"hireDate\":\"2020-01-01\",\"departmentId\":1}"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.matricule").value("E1"));
    }

    @Test void shouldReturnBadRequestForInvalidEmployee() throws Exception {
        mvc.perform(post("/api/employees").contentType("application/json").content("{}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.status").value(400)).andExpect(jsonPath("$.errors.matricule").exists());
    }

    @Test void shouldReturnNotFoundForUnknownEmployee() throws Exception {
        doThrow(new ma.atlasrh.exception.ResourceNotFoundException("introuvable")).when(service).getById(99L);
        mvc.perform(get("/api/employees/99")).andExpect(status().isNotFound()).andExpect(jsonPath("$.path").value("/api/employees/99"));
    }

    @Test void shouldReturnBadRequestWhenRequiredHeaderIsMissing() throws Exception {
        mvc.perform(get("/api/employees/me/seniority")).andExpect(status().isBadRequest()).andExpect(jsonPath("$.status").value(400));
    }
}

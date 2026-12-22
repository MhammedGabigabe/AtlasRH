package ma.atlasrh.controller;

import ma.atlasrh.dto.request.EmployeeRequest;
import ma.atlasrh.dto.response.EmployeeResponse;
import ma.atlasrh.service.EmployeeService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

import java.time.LocalDate;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.isNull;
import static org.mockito.Mockito.doThrow;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(EmployeeController.class)
@AutoConfigureMockMvc(addFilters = false)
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

    @Test void shouldBindPageableQueryParametersForSearch() throws Exception {
        EmployeeResponse employee = new EmployeeResponse(1L, "E1", "Nom", "Prenom", "e@test.ma", "Dev",
                LocalDate.of(2020, 1, 1), 1L, "IT", null);
        when(service.search(isNull(), isNull(), org.mockito.ArgumentMatchers.any(Pageable.class)))
                .thenReturn(new PageImpl<>(java.util.List.of(employee), org.springframework.data.domain.PageRequest.of(1, 3), 4));

        mvc.perform(get("/api/employees?page=1&size=3&sort=lastName,asc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.number").value(1))
                .andExpect(jsonPath("$.size").value(3))
                .andExpect(jsonPath("$.totalElements").value(4))
                .andExpect(jsonPath("$.content[0].lastName").value("Nom"));

        verify(service, times(1)).search(isNull(), isNull(),
                org.mockito.ArgumentMatchers.argThat(pageable -> pageable.getPageNumber() == 1
                        && pageable.getPageSize() == 3
                        && pageable.getSort().getOrderFor("lastName").isAscending()));
    }
}

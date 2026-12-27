package ma.atlasrh.service;

import ma.atlasrh.dto.request.EmployeeRequest;
import ma.atlasrh.entity.Department;
import ma.atlasrh.entity.Employee;
import ma.atlasrh.enums.Role;
import ma.atlasrh.exception.BadRequestException;
import ma.atlasrh.exception.DuplicateResourceException;
import ma.atlasrh.exception.ResourceNotFoundException;
import ma.atlasrh.mapper.EmployeeMapper;
import ma.atlasrh.repository.DepartmentRepository;
import ma.atlasrh.repository.EmployeeRepository;
import ma.atlasrh.security.CurrentEmployee;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.Optional;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class EmployeeServiceTest {
    @Mock EmployeeRepository employees;
    @Mock DepartmentRepository departments;
    @Mock EmployeeMapper mapper;
    @Mock CurrentEmployee currentEmployee;
    @InjectMocks EmployeeService service;

    private EmployeeRequest request(Long managerId) {
        return new EmployeeRequest("E-NEW", "Nom", "Prenom", "new@test.ma", "Dev", LocalDate.of(2020, 1, 1), 1L, managerId);
    }

    @Test void shouldCreateEmployeeWhenDataIsUnique() {
        Department department = new Department(); department.setId(1L);
        Employee saved = new Employee(); saved.setId(7L);
        when(departments.findById(1L)).thenReturn(Optional.of(department));
        when(employees.save(any())).thenReturn(saved);
        when(mapper.toEntity(any())).thenReturn(new Employee());
        service.create(request(null));
        verify(employees).save(any(Employee.class));
    }

    @Test void shouldRejectDuplicateMatricule() {
        when(employees.existsByMatricule("E-NEW")).thenReturn(true);
        assertThatThrownBy(() -> service.create(request(null))).isInstanceOf(DuplicateResourceException.class);
        verify(employees, never()).save(any());
    }

    @Test void shouldRejectDuplicateEmail() {
        when(employees.existsByEmail("new@test.ma")).thenReturn(true);
        assertThatThrownBy(() -> service.create(request(null))).isInstanceOf(DuplicateResourceException.class);
    }

    @Test void shouldRejectEmployeeAsOwnManager() {
        Employee employee = new Employee(); employee.setId(7L);
        when(employees.findById(7L)).thenReturn(Optional.of(employee));
        assertThatThrownBy(() -> service.update(7L, request(7L))).isInstanceOf(BadRequestException.class);
    }

    @Test void shouldRejectUnknownDepartment() {
        when(departments.findById(1L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.create(request(null))).isInstanceOf(ResourceNotFoundException.class);
    }

    @Test void shouldRejectUnknownEmployee() {
        when(employees.findById(99L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.getById(99L)).isInstanceOf(ResourceNotFoundException.class);
    }

    @Test void shouldRestrictManagerSearchAndTeamToCurrentId() {
        var page = PageRequest.of(0, 10);
        when(currentEmployee.id()).thenReturn(1L);
        when(employees.existsById(1L)).thenReturn(true);
        when(employees.findByManagerId(1L, page)).thenReturn(new PageImpl<>(java.util.List.of()));
        when(employees.search("", null, 1L, page)).thenReturn(new PageImpl<>(java.util.List.of()));

        service.getTeam(page);
        service.search(null, null, page);

        verify(employees).findByManagerId(1L, page);
        verify(employees).search("", null, 1L, page);
    }

    @Test void shouldKeepGlobalSearchForRh() {
        var page = PageRequest.of(0, 10);
        when(currentEmployee.hasRole(Role.RH)).thenReturn(true);
        when(employees.search("Nom", 3L, null, page)).thenReturn(new PageImpl<>(java.util.List.of()));
        service.search("Nom", 3L, page);
        verify(employees).search("Nom", 3L, null, page);
    }

    @Test void shouldReturnSeniorityForPastHireDate() {
        Employee e = new Employee(); e.setHireDate(LocalDate.now().minusYears(2)); when(employees.findById(1L)).thenReturn(Optional.of(e));
        when(currentEmployee.id()).thenReturn(1L);
        org.assertj.core.api.Assertions.assertThat(service.getMySeniority().years()).isEqualTo(2);
    }
}

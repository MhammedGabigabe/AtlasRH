package ma.atlasrh.service;

import ma.atlasrh.dto.request.RegisterRequest;
import ma.atlasrh.dto.response.RegisterResponse;
import ma.atlasrh.entity.Department;
import ma.atlasrh.entity.Employee;
import ma.atlasrh.enums.Role;
import ma.atlasrh.exception.BadRequestException;
import ma.atlasrh.exception.DuplicateResourceException;
import ma.atlasrh.mapper.EmployeeMapper;
import ma.atlasrh.repository.DepartmentRepository;
import ma.atlasrh.repository.EmployeeRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mapstruct.factory.Mappers;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDate;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceImplTest {
    @Mock EmployeeRepository employees;
    @Mock DepartmentRepository departments;
    @Mock PasswordEncoder encoder;

    private AuthService service() {
        return new AuthServiceImpl(employees, departments, Mappers.getMapper(EmployeeMapper.class), encoder);
    }

    private RegisterRequest request(String password) {
        return new RegisterRequest("AV41", "Test", "Aya", "Aya41@example.org", password,
                "Dev", LocalDate.of(2026, 1, 1), 1L, null);
    }

    @Test
    void savesEmployeeWithEncodedPasswordAndServerRole() {
        Department department = new Department();
        RegisterRequest request = request("Inscription41!");
        when(departments.findById(1L)).thenReturn(Optional.of(department));
        when(encoder.encode(request.password())).thenReturn("encoded");
        when(employees.saveAndFlush(any(Employee.class))).thenAnswer(call -> {
            Employee employee = call.getArgument(0);
            employee.setId(41L);
            return employee;
        });

        RegisterResponse response = service().register(request);

        ArgumentCaptor<Employee> saved = ArgumentCaptor.forClass(Employee.class);
        verify(employees).saveAndFlush(saved.capture());
        verify(encoder).encode(request.password());
        assertEquals("encoded", saved.getValue().getPassword());
        assertSame(department, saved.getValue().getDepartment());
        assertEquals(Role.EMPLOYEE, saved.getValue().getRole());
        assertEquals(41L, response.id());
        assertEquals("aya41@example.org", response.email());
    }

    @Test
    void rejectsDuplicateEmailBeforeEncoding() {
        when(employees.existsByEmailIgnoreCase("aya41@example.org")).thenReturn(true);
        assertThrows(DuplicateResourceException.class, () -> service().register(request("Inscription41!")));
        verify(employees, never()).saveAndFlush(any());
        verifyNoInteractions(encoder, departments);
    }

    @Test
    void rejectsDuplicateMatricule() {
        when(employees.existsByMatricule("AV41")).thenReturn(true);
        assertThrows(DuplicateResourceException.class, () -> service().register(request("Inscription41!")));
        verify(employees, never()).saveAndFlush(any());
    }

    @Test
    void rejectsMissingDepartment() {
        assertThrows(BadRequestException.class, () -> service().register(request("Inscription41!")));
        verifyNoInteractions(encoder);
    }

    @Test
    void rejectsPasswordsExceedingBcryptByteLimit() {
        assertThrows(BadRequestException.class, () -> service().register(request("é".repeat(36) + "1")));
        verifyNoInteractions(encoder, employees);
    }
}

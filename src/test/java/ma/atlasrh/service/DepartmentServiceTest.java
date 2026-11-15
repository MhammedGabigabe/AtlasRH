package ma.atlasrh.service;

import ma.atlasrh.dto.request.DepartmentRequest;
import ma.atlasrh.entity.Department;
import ma.atlasrh.exception.ConflictException;
import ma.atlasrh.exception.DuplicateResourceException;
import ma.atlasrh.mapper.DepartmentMapper;
import ma.atlasrh.repository.DepartmentRepository;
import ma.atlasrh.repository.EmployeeRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DepartmentServiceTest {
    @Mock DepartmentRepository departments; @Mock EmployeeRepository employees; @Mock DepartmentMapper mapper;
    @InjectMocks DepartmentService service;

    @Test void shouldCreateUniqueDepartment() {
        when(departments.existsByName("IT")).thenReturn(false); when(mapper.toEntity(any())).thenReturn(new Department()); when(departments.save(any())).thenAnswer(i -> i.getArgument(0));
        service.create(new DepartmentRequest("IT", "Tech")); verify(departments).save(any(Department.class));
    }
    @Test void shouldRejectDuplicateDepartment() { when(departments.existsByName("IT")).thenReturn(true); assertThatThrownBy(() -> service.create(new DepartmentRequest("IT", null))).isInstanceOf(DuplicateResourceException.class); }
    @Test void shouldRejectDeletingDepartmentWithEmployees() { Department d = new Department(); d.setName("IT"); when(departments.findById(1L)).thenReturn(Optional.of(d)); when(employees.existsByDepartmentId(1L)).thenReturn(true); assertThatThrownBy(() -> service.delete(1L)).isInstanceOf(ConflictException.class); }

    @Test void shouldUpdateReadListAndDeleteEmptyDepartment() { Department d = new Department(); d.setId(1L); d.setName("IT"); when(departments.findById(1L)).thenReturn(Optional.of(d)); when(departments.save(d)).thenReturn(d); when(departments.findAll(any(org.springframework.data.domain.Pageable.class))).thenReturn(new PageImpl<>(java.util.List.of(d))); when(employees.existsByDepartmentId(1L)).thenReturn(false); when(mapper.toResponse(d)).thenReturn(new ma.atlasrh.dto.response.DepartmentResponse(1L, "IT", null));
        service.update(1L, new DepartmentRequest("IT2", null)); service.getById(1L); service.getAll(PageRequest.of(0, 10)); service.delete(1L); verify(departments).delete(d);
    }
}

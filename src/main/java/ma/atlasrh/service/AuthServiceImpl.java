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
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;

@Service
public class AuthServiceImpl implements AuthService {
    private final EmployeeRepository employees;
    private final DepartmentRepository departments;
    private final EmployeeMapper mapper;
    private final PasswordEncoder encoder;

    public AuthServiceImpl(EmployeeRepository employees, DepartmentRepository departments,
                           EmployeeMapper mapper, PasswordEncoder encoder) {
        this.employees = employees;
        this.departments = departments;
        this.mapper = mapper;
        this.encoder = encoder;
    }

    @Override
    @Transactional
    public RegisterResponse register(RegisterRequest request) {
        if (request.password().getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new BadRequestException("Le mot de passe dépasse la limite BCrypt de 72 octets.");
        }
        if (employees.existsByEmailIgnoreCase(request.email())) {
            throw new DuplicateResourceException("Cette adresse e-mail est déjà utilisée.");
        }
        if (employees.existsByMatricule(request.matricule())) {
            throw new DuplicateResourceException("Ce matricule est déjà utilisé.");
        }
        Department department = departments.findById(request.departmentId())
                .orElseThrow(() -> new BadRequestException("Département inconnu."));

        Employee employee = mapper.fromRegistration(request);
        employee.setDepartment(department);
        employee.setRole(Role.EMPLOYEE);
        employee.setPassword(encoder.encode(request.password()));
        return mapper.toRegisterResponse(employees.saveAndFlush(employee));
    }
}

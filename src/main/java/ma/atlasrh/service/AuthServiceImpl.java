package ma.atlasrh.service;

import ma.atlasrh.dto.request.LoginRequest;
import ma.atlasrh.dto.request.RegisterRequest;
import ma.atlasrh.dto.response.LoginResponse;
import ma.atlasrh.dto.response.RegisterResponse;
import ma.atlasrh.entity.Department;
import ma.atlasrh.entity.Employee;
import ma.atlasrh.enums.Role;
import ma.atlasrh.exception.BadRequestException;
import ma.atlasrh.exception.DuplicateResourceException;
import ma.atlasrh.mapper.EmployeeMapper;
import ma.atlasrh.repository.DepartmentRepository;
import ma.atlasrh.repository.EmployeeRepository;
import ma.atlasrh.security.JwtService;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.function.SingletonSupplier;

import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.function.Supplier;

@Service
public class AuthServiceImpl implements AuthService {
    private final EmployeeRepository employees;
    private final DepartmentRepository departments;
    private final EmployeeMapper mapper;
    private final PasswordEncoder encoder;
    private final JwtService jwtService;
    private final Supplier<String> dummyHash;

    public AuthServiceImpl(EmployeeRepository employees, DepartmentRepository departments,
                           EmployeeMapper mapper, PasswordEncoder encoder, JwtService jwtService) {
        this.employees = employees;
        this.departments = departments;
        this.mapper = mapper;
        this.encoder = encoder;
        this.jwtService = jwtService;
        // Conserver un coût BCrypt comparable même si l'adresse est inconnue.
        this.dummyHash = SingletonSupplier.of(() -> encoder.encode(UUID.randomUUID().toString()));
    }

    @Override
    @Transactional(readOnly = true)
    public LoginResponse login(LoginRequest request) {
        if (request.password().getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new BadRequestException("Le mot de passe dépasse la limite BCrypt de 72 octets.");
        }
        var employee = employees.findByEmailIgnoreCase(request.email());
        String hash = employee.map(Employee::getPassword).orElseGet(dummyHash);
        if (!encoder.matches(request.password(), hash) || employee.isEmpty()) {
            throw new BadCredentialsException("Identifiants incorrects.");
        }
        return new LoginResponse(jwtService.generateToken(employee.orElseThrow()), "Bearer");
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

package ma.atlasrh.controller;

import jakarta.validation.Valid;
import ma.atlasrh.dto.request.EmployeeRequest;
import ma.atlasrh.dto.request.EmployeeProfileUpdateRequest;
import ma.atlasrh.dto.response.EmployeeResponse;
import ma.atlasrh.dto.response.EmployeeSeniorityResponse;
import ma.atlasrh.service.EmployeeService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/employees")
public class EmployeeController {

    private final EmployeeService employeeService;

    public EmployeeController(EmployeeService employeeService) {
        this.employeeService = employeeService;
    }

    @PostMapping
    @PreAuthorize("hasRole('RH')")
    public ResponseEntity<EmployeeResponse> create(@Valid @RequestBody EmployeeRequest request) {
        EmployeeResponse response = employeeService.create(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PutMapping("/me")
    @PreAuthorize("hasAnyRole('EMPLOYEE', 'MANAGER', 'RH')")
    public EmployeeResponse update(@AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody EmployeeProfileUpdateRequest request) {
        return employeeService.updateProfile(employeeId(jwt), request);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('EMPLOYEE', 'MANAGER', 'RH')")
    public EmployeeResponse getById(@PathVariable Long id) {
        return employeeService.getById(id);
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('MANAGER', 'RH')")
    public Page<EmployeeResponse> search(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) Long departmentId,
            @ParameterObject @PageableDefault(size = 10, sort = "lastName") Pageable pageable) {
        return employeeService.search(search, departmentId, pageable);
    }

    @GetMapping("/me/seniority")
    @PreAuthorize("hasAnyRole('EMPLOYEE', 'MANAGER', 'RH')")
    public EmployeeSeniorityResponse getMySeniority(
            @AuthenticationPrincipal Jwt jwt) {
        return employeeService.getMySeniority(employeeId(jwt));
    }

    @GetMapping("/me/team")
    @PreAuthorize("hasAnyRole('MANAGER', 'RH')")
    public Page<EmployeeResponse> getTeam(
            @AuthenticationPrincipal Jwt jwt,
            @ParameterObject @PageableDefault(size = 10, sort = "lastName") Pageable pageable) {
        return employeeService.getTeam(employeeId(jwt), pageable);
    }

    private Long employeeId(Jwt jwt) {
        return jwt == null ? null : Long.valueOf(jwt.getSubject());
    }
}

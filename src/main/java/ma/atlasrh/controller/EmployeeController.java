package ma.atlasrh.controller;

import jakarta.validation.Valid;
import ma.atlasrh.dto.request.EmployeeRequest;
import ma.atlasrh.dto.request.EmployeeProfileUpdateRequest;
import ma.atlasrh.dto.response.EmployeeResponse;
import ma.atlasrh.dto.response.EmployeeSeniorityResponse;
import ma.atlasrh.service.EmployeeService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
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
    public ResponseEntity<EmployeeResponse> create(@Valid @RequestBody EmployeeRequest request) {
        EmployeeResponse response = employeeService.create(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PutMapping("/me")
    public EmployeeResponse update(@Valid @RequestBody EmployeeProfileUpdateRequest request) {
        return employeeService.updateProfile(request);
    }

    @GetMapping("/{id}")
    public EmployeeResponse getById(@PathVariable Long id) {
        return employeeService.getById(id);
    }

    @GetMapping
    public Page<EmployeeResponse> search(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) Long departmentId,
            @PageableDefault(size = 10, sort = "lastName") Pageable pageable) {
        return employeeService.search(search, departmentId, pageable);
    }

    @GetMapping("/me/seniority")
    public EmployeeSeniorityResponse getMySeniority() {
        return employeeService.getMySeniority();
    }

    @GetMapping("/me/team")
    public Page<EmployeeResponse> getTeam(
            @PageableDefault(size = 10, sort = "lastName") Pageable pageable) {
        return employeeService.getTeam(pageable);
    }
}

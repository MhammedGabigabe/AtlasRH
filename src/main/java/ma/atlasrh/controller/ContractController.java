package ma.atlasrh.controller;

import jakarta.validation.Valid;
import ma.atlasrh.dto.request.ContractRequest;
import ma.atlasrh.dto.response.ContractResponse;
import ma.atlasrh.service.ContractService;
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
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api")
public class ContractController {

    private final ContractService contractService;

    public ContractController(ContractService contractService) {
        this.contractService = contractService;
    }

    @PostMapping("/employees/{employeeId}/contracts")
    @PreAuthorize("hasRole('RH')")
    public ResponseEntity<ContractResponse> create(@AuthenticationPrincipal Jwt jwt,
                                                   @PathVariable Long employeeId,
                                                   @Valid @RequestBody ContractRequest request) {
        authenticatedRhId(jwt);
        ContractResponse response = contractService.create(employeeId, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    private Long authenticatedRhId(Jwt jwt) {
        if (jwt == null || jwt.getSubject() == null || jwt.getSubject().isBlank()) {
            throw new IllegalStateException("L'identifiant du RH authentifié est manquant.");
        }
        return Long.valueOf(jwt.getSubject());
    }

    @PutMapping("/contracts/{contractId}/terminate")
    @PreAuthorize("hasRole('RH')")
    public ContractResponse terminate(@PathVariable Long contractId) {
        return contractService.terminate(contractId);
    }

    @GetMapping("/employees/{employeeId}/contracts")
    @PreAuthorize("hasRole('RH')")
    public List<ContractResponse> getHistory(@PathVariable Long employeeId) {
        return contractService.getHistory(employeeId);
    }
}

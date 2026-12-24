package ma.atlasrh.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import ma.atlasrh.dto.request.LeaveRequestCreateRequest;
import ma.atlasrh.dto.request.LeaveRequestDecisionRequest;
import ma.atlasrh.dto.request.LeaveRequestRejectionRequest;
import ma.atlasrh.dto.response.LeaveRequestResponse;
import ma.atlasrh.enums.LeaveRequestStatus;
import ma.atlasrh.service.LeaveRequestService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/leave-requests")
@Tag(name = "Demandes de congé")
public class LeaveRequestController {

        private final LeaveRequestService leaveRequestService;

        public LeaveRequestController(LeaveRequestService leaveRequestService) {
                this.leaveRequestService = leaveRequestService;
        }

        @PostMapping
        @Operation(summary = "Créer une demande de congé", description = "L'employé est identifié par l'en-tête X-Employee-Id.")
        public ResponseEntity<LeaveRequestResponse> create(
                        @AuthenticationPrincipal(expression = "id") Long employeeId,
                        @Valid @RequestBody LeaveRequestCreateRequest request) {
                return ResponseEntity.status(HttpStatus.CREATED)
                                .body(leaveRequestService.create(employeeId, request));
        }

        @GetMapping("/me")
        @Operation(summary = "Consulter mes demandes de congé", description = "Retourne uniquement les demandes de l'employé identifié par X-Employee-Id, avec un filtre optionnel par statut.")
        public Page<LeaveRequestResponse> findMine(
                        @AuthenticationPrincipal(expression = "id") Long employeeId,
                        @RequestParam(required = false) LeaveRequestStatus status,
                        @ParameterObject @PageableDefault(size = 10, sort = "startDate", direction = Sort.Direction.DESC) Pageable pageable) {
                return leaveRequestService.findMine(employeeId, status, pageable);
        }

        @GetMapping("/team/pending")
        @PreAuthorize("hasAnyRole('MANAGER', 'RH')")
        @Operation(summary = "Consulter les demandes en attente de mon équipe", description = "Retourne uniquement les demandes EN_ATTENTE des employés rattachés au manager identifié par X-Employee-Id.")
        public Page<LeaveRequestResponse> findPendingTeam(
                        @AuthenticationPrincipal(expression = "id") Long managerId,
                        @ParameterObject @PageableDefault(size = 10, sort = "startDate", direction = Sort.Direction.DESC) Pageable pageable) {
                return leaveRequestService.findPendingTeam(managerId, pageable);
        }

        @PatchMapping("/{id}/cancel")
        @Operation(summary = "Annuler une demande de congé", description = "Annule une demande appartenant à l'employé identifié par X-Employee-Id, uniquement si elle est EN_ATTENTE.")
        public LeaveRequestResponse cancel(
                        @RequestHeader("X-Employee-Id") Long employeeId,
                        @PathVariable Long id) {
                return leaveRequestService.cancel(employeeId, id);
        }

        @PatchMapping("/{id}/approve")
        @Operation(summary = "Approuver une demande de congé", description = "Approuve une demande EN_ATTENTE d'un employé rattaché au manager identifié par X-Employee-Id.")
        public LeaveRequestResponse approve(
                        @RequestHeader("X-Employee-Id") Long managerId,
                        @PathVariable Long id,
                        @Valid @RequestBody(required = false) LeaveRequestDecisionRequest decisionRequest) {
                return leaveRequestService.approve(managerId, id, decisionRequest);
        }

        @PatchMapping("/{id}/reject")
        @Operation(summary = "Refuser une demande de congé", description = "Refuse une demande EN_ATTENTE d'un employé rattaché au manager identifié par X-Employee-Id, avec un commentaire obligatoire.")
        public LeaveRequestResponse reject(
                        @RequestHeader("X-Employee-Id") Long managerId,
                        @PathVariable Long id,
                        @Valid @RequestBody LeaveRequestRejectionRequest rejectionRequest) {
                return leaveRequestService.reject(managerId, id, rejectionRequest);
        }
}

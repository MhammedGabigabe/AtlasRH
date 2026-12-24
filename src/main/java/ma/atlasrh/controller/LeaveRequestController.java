package ma.atlasrh.controller;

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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/leave-requests")
public class LeaveRequestController {

        private final LeaveRequestService leaveRequestService;

        public LeaveRequestController(LeaveRequestService leaveRequestService) {
                this.leaveRequestService = leaveRequestService;
        }

        @PostMapping
        @PreAuthorize("hasAnyRole('EMPLOYEE', 'MANAGER', 'RH')")
        public ResponseEntity<LeaveRequestResponse> create(
                        @AuthenticationPrincipal(expression = "id") Long employeeId,
                        @Valid @RequestBody LeaveRequestCreateRequest request) {
                return ResponseEntity.status(HttpStatus.CREATED)
                                .body(leaveRequestService.create(employeeId, request));
        }

        @GetMapping("/me")
        @PreAuthorize("hasAnyRole('EMPLOYEE', 'MANAGER', 'RH')")
        public Page<LeaveRequestResponse> findMine(
                        @AuthenticationPrincipal(expression = "id") Long employeeId,
                        @RequestParam(required = false) LeaveRequestStatus status,
                        @ParameterObject @PageableDefault(size = 10, sort = "startDate", direction = Sort.Direction.DESC) Pageable pageable) {
                return leaveRequestService.findMine(employeeId, status, pageable);
        }

        @GetMapping("/team/pending")
        @PreAuthorize("hasAnyRole('MANAGER', 'RH')")
        public Page<LeaveRequestResponse> findPendingTeam(
                        @AuthenticationPrincipal(expression = "id") Long managerId,
                        @ParameterObject @PageableDefault(size = 10, sort = "startDate", direction = Sort.Direction.DESC) Pageable pageable) {
                return leaveRequestService.findPendingTeam(managerId, pageable);
        }

        @PatchMapping("/{id}/cancel")
        @PreAuthorize("hasAnyRole('EMPLOYEE', 'MANAGER', 'RH')")
        public LeaveRequestResponse cancel(
                        @AuthenticationPrincipal(expression = "id") Long employeeId,
                        @PathVariable Long id) {
                return leaveRequestService.cancel(employeeId, id);
        }

        @PatchMapping("/{id}/approve")
        @PreAuthorize("hasRole('MANAGER')")
        public LeaveRequestResponse approve(
                        @AuthenticationPrincipal(expression = "id") Long managerId,
                        @PathVariable Long id,
                        @Valid @RequestBody(required = false) LeaveRequestDecisionRequest decisionRequest) {
                return leaveRequestService.approve(managerId, id, decisionRequest);
        }

        @PatchMapping("/{id}/reject")
        @PreAuthorize("hasRole('MANAGER')")
        public LeaveRequestResponse reject(
                        @AuthenticationPrincipal(expression = "id") Long managerId,
                        @PathVariable Long id,
                        @Valid @RequestBody LeaveRequestRejectionRequest rejectionRequest) {
                return leaveRequestService.reject(managerId, id, rejectionRequest);
        }

}

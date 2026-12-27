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
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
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
        public ResponseEntity<LeaveRequestResponse> create(
                        @Valid @RequestBody LeaveRequestCreateRequest request) {
                return ResponseEntity.status(HttpStatus.CREATED)
                                .body(leaveRequestService.create(request));
        }

        @GetMapping("/me")
        public Page<LeaveRequestResponse> findMine(
                        @RequestParam(required = false) LeaveRequestStatus status,
                        @PageableDefault(size = 10, sort = "startDate", direction = Sort.Direction.DESC) Pageable pageable) {
                return leaveRequestService.findMine(status, pageable);
        }

        @GetMapping("/team/pending")
        public Page<LeaveRequestResponse> findPendingTeam(
                        @PageableDefault(size = 10, sort = "startDate", direction = Sort.Direction.DESC) Pageable pageable) {
                return leaveRequestService.findPendingTeam(pageable);
        }

        @PatchMapping("/{id}/cancel")
        public LeaveRequestResponse cancel(@PathVariable Long id) {
                return leaveRequestService.cancel(id);
        }

        @PatchMapping("/{id}/approve")
        public LeaveRequestResponse approve(
                        @PathVariable Long id,
                        @Valid @RequestBody(required = false) LeaveRequestDecisionRequest decisionRequest) {
                return leaveRequestService.approve(id, decisionRequest);
        }

        @PatchMapping("/{id}/reject")
        public LeaveRequestResponse reject(
                        @PathVariable Long id,
                        @Valid @RequestBody LeaveRequestRejectionRequest rejectionRequest) {
                return leaveRequestService.reject(id, rejectionRequest);
        }
}

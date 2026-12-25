package ma.atlasrh.controller;

import ma.atlasrh.dto.response.LeaveBalanceResponse;
import ma.atlasrh.service.LeaveBalanceService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/leave-balances")
public class LeaveBalanceController {

    private final LeaveBalanceService leaveBalanceService;

    public LeaveBalanceController(LeaveBalanceService leaveBalanceService) {
        this.leaveBalanceService = leaveBalanceService;
    }

    @GetMapping("/me")
    public List<LeaveBalanceResponse> findMine(
            @RequestHeader("X-Employee-Id") Long employeeId) {
        return leaveBalanceService.findMine(employeeId);
    }
}

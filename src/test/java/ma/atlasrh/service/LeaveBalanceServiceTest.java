package ma.atlasrh.service;

import ma.atlasrh.entity.LeaveType;
import ma.atlasrh.mapper.LeaveBalanceMapper;
import ma.atlasrh.repository.*;
import ma.atlasrh.dto.response.LeaveBalanceResponse;
import ma.atlasrh.security.CurrentEmployee;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class LeaveBalanceServiceTest {
    @Mock EmployeeRepository employees; @Mock LeaveTypeRepository types; @Mock LeaveRequestRepository requests; @Mock LeaveBalanceMapper mapper;
    @Mock CurrentEmployee currentEmployee;
    @InjectMocks LeaveBalanceService service;

    @Test void shouldCalculateRemainingBalanceFromApprovedDays() {
        LeaveType type = new LeaveType(); type.setId(1L); type.setName("ANNUEL"); type.setDaysPerYear(18);
        when(employees.existsById(1L)).thenReturn(true); when(types.findAllByOrderByNameAsc()).thenReturn(List.of(type)); when(requests.sumApprovedDaysForYear(anyLong(), anyLong(), any(), any(), any())).thenReturn(5L); when(mapper.toResponse(type)).thenReturn(new LeaveBalanceResponse("ANNUEL", 18, 0, 18));
        when(currentEmployee.id()).thenReturn(1L);
        assertThat(service.findMine().get(0).remainingDays()).isEqualTo(13);
    }
}

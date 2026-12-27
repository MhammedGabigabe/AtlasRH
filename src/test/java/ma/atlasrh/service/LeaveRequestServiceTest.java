package ma.atlasrh.service;

import ma.atlasrh.dto.request.*;
import ma.atlasrh.entity.*;
import ma.atlasrh.enums.LeaveRequestStatus;
import ma.atlasrh.exception.BadRequestException;
import ma.atlasrh.exception.ConflictException;
import ma.atlasrh.mapper.LeaveRequestMapper;
import ma.atlasrh.repository.*;
import ma.atlasrh.security.CurrentEmployee;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.Optional;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import java.util.stream.Stream;

@ExtendWith(MockitoExtension.class)
class LeaveRequestServiceTest {
    @Mock LeaveRequestRepository requests; @Mock LeaveTypeRepository types; @Mock EmployeeRepository employees; @Mock LeaveRequestMapper mapper;
    @Mock CurrentEmployee currentEmployee;
    @InjectMocks LeaveRequestService service;

    @BeforeEach
    void authenticateEmployee() {
        when(currentEmployee.id()).thenReturn(1L);
    }

    private LeaveRequestCreateRequest request(LocalDate start, LocalDate end) { return new LeaveRequestCreateRequest(1L, start, end, "repos"); }
    private Employee employee() { Employee e = new Employee(); e.setId(1L); Employee manager = new Employee(); manager.setId(2L); e.setManager(manager); return e; }
    private LeaveType type() { LeaveType t = new LeaveType(); t.setId(1L); t.setDaysPerYear(20); return t; }

    @Test void shouldCalculateBusinessDaysAndCreateRequest() {
        when(employees.findById(1L)).thenReturn(Optional.of(employee())); when(types.findById(1L)).thenReturn(Optional.of(type()));
        when(requests.existsByEmployeeIdAndStatusInAndStartDateLessThanEqualAndEndDateGreaterThanEqual(anyLong(), any(), any(), any())).thenReturn(false);
        when(requests.sumDaysByEmployeeAndLeaveTypeAndStatuses(anyLong(), anyLong(), any())).thenReturn(0L);
        when(mapper.toEntity(any())).thenReturn(new LeaveRequest()); when(requests.save(any())).thenAnswer(i -> i.getArgument(0));
        service.create(request(LocalDate.of(2026, 11, 2), LocalDate.of(2026, 11, 6)));
        ArgumentCaptor<LeaveRequest> captor = ArgumentCaptor.forClass(LeaveRequest.class); verify(requests).save(captor.capture());
        org.assertj.core.api.Assertions.assertThat(captor.getValue().getNumberOfDays()).isEqualTo(5);
    }

    @Test void shouldRejectReversedDates() {
        when(employees.findById(1L)).thenReturn(Optional.of(employee())); when(types.findById(1L)).thenReturn(Optional.of(type()));
        assertThatThrownBy(() -> service.create(request(LocalDate.of(2026, 11, 7), LocalDate.of(2026, 11, 6)))).isInstanceOf(BadRequestException.class);
    }

    @Test void shouldRejectWeekendOnlyPeriod() {
        when(employees.findById(1L)).thenReturn(Optional.of(employee())); when(types.findById(1L)).thenReturn(Optional.of(type()));
        assertThatThrownBy(() -> service.create(request(LocalDate.of(2026, 11, 7), LocalDate.of(2026, 11, 8)))).isInstanceOf(BadRequestException.class);
    }

    @Test void shouldRejectInsufficientLeaveBalance() {
        when(employees.findById(1L)).thenReturn(Optional.of(employee())); when(types.findById(1L)).thenReturn(Optional.of(type()));
        when(requests.existsByEmployeeIdAndStatusInAndStartDateLessThanEqualAndEndDateGreaterThanEqual(anyLong(), any(), any(), any())).thenReturn(false);
        when(requests.sumDaysByEmployeeAndLeaveTypeAndStatuses(anyLong(), anyLong(), any())).thenReturn(20L);
        assertThatThrownBy(() -> service.create(request(LocalDate.of(2026, 11, 2), LocalDate.of(2026, 11, 6)))).isInstanceOf(ConflictException.class);
    }

    @Test void shouldApprovePendingRequestByResponsibleManager() {
        LeaveRequest r = new LeaveRequest(); r.setStatus(LeaveRequestStatus.EN_ATTENTE); r.setEmployee(employee());
        when(requests.findById(4L)).thenReturn(Optional.of(r)); when(requests.save(r)).thenReturn(r);
        when(currentEmployee.id()).thenReturn(2L);
        service.approve(4L, new LeaveRequestDecisionRequest("OK"));
        org.assertj.core.api.Assertions.assertThat(r.getStatus()).isEqualTo(LeaveRequestStatus.APPROUVEE);
    }

    @Test void shouldRejectCancellationByAnotherEmployee() {
        LeaveRequest r = new LeaveRequest(); r.setStatus(LeaveRequestStatus.EN_ATTENTE); r.setEmployee(employee()); when(requests.findById(4L)).thenReturn(Optional.of(r));
        when(currentEmployee.id()).thenReturn(99L);
        assertThatThrownBy(() -> service.cancel(4L)).isInstanceOf(AccessDeniedException.class);
        verify(requests, never()).save(any());
    }

    @Test void shouldCancelOwnPendingRequest() {
        LeaveRequest r = new LeaveRequest(); r.setStatus(LeaveRequestStatus.EN_ATTENTE); r.setEmployee(employee()); when(requests.findById(4L)).thenReturn(Optional.of(r)); when(requests.save(r)).thenReturn(r);
        service.cancel(4L);
        org.assertj.core.api.Assertions.assertThat(r.getStatus()).isEqualTo(LeaveRequestStatus.ANNULEE);
    }

    @Test void shouldRejectOverlappingRequest() { when(employees.findById(1L)).thenReturn(Optional.of(employee())); when(types.findById(1L)).thenReturn(Optional.of(type())); when(requests.existsByEmployeeIdAndStatusInAndStartDateLessThanEqualAndEndDateGreaterThanEqual(anyLong(), any(), any(), any())).thenReturn(true);
        assertThatThrownBy(() -> service.create(request(LocalDate.of(2026, 11, 2), LocalDate.of(2026, 11, 6)))).isInstanceOf(ConflictException.class); }

    @Test void shouldFindMineWithAndWithoutStatusAndFindTeam() { when(employees.existsById(anyLong())).thenReturn(true); when(requests.findByEmployeeId(anyLong(), any())).thenReturn(new PageImpl<>(java.util.List.of())); when(requests.findByEmployeeIdAndStatus(anyLong(), any(), any())).thenReturn(new PageImpl<>(java.util.List.of())); when(requests.findByTeamManagerIdAndStatus(anyLong(), any(), any())).thenReturn(new PageImpl<>(java.util.List.of()));
        service.findMine(null, PageRequest.of(0, 10)); service.findMine(LeaveRequestStatus.EN_ATTENTE, PageRequest.of(0, 10)); service.findPendingTeam(PageRequest.of(0, 10)); verify(requests).findByEmployeeIdAndStatus(anyLong(), any(), any()); }

    @Test void shouldRejectPendingRequestByWrongManager() {
        LeaveRequest request = new LeaveRequest();
        request.setStatus(LeaveRequestStatus.EN_ATTENTE);
        request.setEmployee(employee());
        when(requests.findById(4L)).thenReturn(Optional.of(request));
        when(currentEmployee.id()).thenReturn(99L);
        assertThatThrownBy(() -> service.approve(4L, null)).isInstanceOf(AccessDeniedException.class);
        verify(requests, never()).save(any());
    }

    @ParameterizedTest(name = "{0} compte la période")
    @MethodSource("businessDayPeriods")
    void shouldCountBusinessDaysForSeveralPeriods(LocalDate start, LocalDate end, int expected) {
        when(employees.findById(1L)).thenReturn(Optional.of(employee())); when(types.findById(1L)).thenReturn(Optional.of(type()));
        when(requests.existsByEmployeeIdAndStatusInAndStartDateLessThanEqualAndEndDateGreaterThanEqual(anyLong(), any(), any(), any())).thenReturn(false); when(requests.sumDaysByEmployeeAndLeaveTypeAndStatuses(anyLong(), anyLong(), any())).thenReturn(0L); when(mapper.toEntity(any())).thenReturn(new LeaveRequest()); when(requests.save(any())).thenAnswer(i -> i.getArgument(0));
        service.create(request(start, end)); ArgumentCaptor<LeaveRequest> captor = ArgumentCaptor.forClass(LeaveRequest.class); verify(requests).save(captor.capture()); org.assertj.core.api.Assertions.assertThat(captor.getValue().getNumberOfDays()).isEqualTo(expected);
    }

    private static Stream<Arguments> businessDayPeriods() { return Stream.of(Arguments.of(LocalDate.of(2026, 11, 2), LocalDate.of(2026, 11, 2), 1), Arguments.of(LocalDate.of(2026, 11, 2), LocalDate.of(2026, 11, 13), 10), Arguments.of(LocalDate.of(2026, 11, 6), LocalDate.of(2026, 11, 9), 2)); }
}

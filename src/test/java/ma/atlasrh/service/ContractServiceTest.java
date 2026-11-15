package ma.atlasrh.service;

import ma.atlasrh.dto.request.ContractRequest;
import ma.atlasrh.entity.Contract;
import ma.atlasrh.entity.Employee;
import ma.atlasrh.enums.ContractStatus;
import ma.atlasrh.enums.ContractType;
import ma.atlasrh.exception.BadRequestException;
import ma.atlasrh.exception.ConflictException;
import ma.atlasrh.mapper.ContractMapper;
import ma.atlasrh.repository.ContractRepository;
import ma.atlasrh.repository.EmployeeRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ContractServiceTest {
    @Mock ContractRepository contracts; @Mock EmployeeRepository employees; @Mock ContractMapper mapper;
    @InjectMocks ContractService service;

    private ContractRequest request(ContractType type, LocalDate end) { return new ContractRequest(type, LocalDate.of(2026, 1, 1), end, BigDecimal.valueOf(1000)); }

    @Test void shouldCreateContractWhenNoContractIsInProgress() {
        Employee e = new Employee(); e.setMatricule("E1");
        when(employees.findById(1L)).thenReturn(Optional.of(e)); when(contracts.existsByEmployeeIdAndStatus(1L, ContractStatus.EN_COURS)).thenReturn(false);
        when(mapper.toEntity(any())).thenReturn(new Contract()); when(contracts.save(any())).thenAnswer(i -> i.getArgument(0));
        service.create(1L, request(ContractType.CDI, null));
        verify(contracts).save(any(Contract.class));
    }

    @Test void shouldRejectSecondInProgressContract() {
        Employee e = new Employee(); e.setMatricule("E1"); when(employees.findById(1L)).thenReturn(Optional.of(e));
        when(contracts.existsByEmployeeIdAndStatus(1L, ContractStatus.EN_COURS)).thenReturn(true);
        assertThatThrownBy(() -> service.create(1L, request(ContractType.CDI, null))).isInstanceOf(ConflictException.class);
    }

    @Test void shouldRejectFixedTermWithoutEndDate() {
        when(employees.findById(1L)).thenReturn(Optional.of(new Employee()));
        assertThatThrownBy(() -> service.create(1L, request(ContractType.CDD, null))).isInstanceOf(BadRequestException.class);
    }

    @Test void shouldRejectEndDateBeforeStartDate() {
        when(employees.findById(1L)).thenReturn(Optional.of(new Employee()));
        assertThatThrownBy(() -> service.create(1L, request(ContractType.CDI, LocalDate.of(2025, 1, 1)))).isInstanceOf(BadRequestException.class);
    }

    @Test void shouldRejectTerminatingAlreadyFinishedContract() {
        Contract c = new Contract(); c.setStatus(ContractStatus.TERMINE); when(contracts.findById(1L)).thenReturn(Optional.of(c));
        assertThatThrownBy(() -> service.terminate(1L)).isInstanceOf(ConflictException.class);
    }

    @Test void shouldTerminateInProgressContract() {
        Contract c = new Contract(); c.setId(1L); c.setStatus(ContractStatus.EN_COURS); when(contracts.findById(1L)).thenReturn(Optional.of(c)); when(contracts.save(c)).thenReturn(c);
        service.terminate(1L); org.assertj.core.api.Assertions.assertThat(c.getStatus()).isEqualTo(ContractStatus.TERMINE);
    }

    @Test void shouldReturnContractHistory() {
        when(employees.existsById(1L)).thenReturn(true); when(contracts.findByEmployeeIdOrderByStartDateDesc(1L)).thenReturn(List.of()); service.getHistory(1L); verify(contracts).findByEmployeeIdOrderByStartDateDesc(1L);
    }
}

package ma.atlasrh.service;

import ma.atlasrh.dto.request.LeaveRequestCreateRequest;
import ma.atlasrh.dto.request.LeaveRequestDecisionRequest;
import ma.atlasrh.dto.request.LeaveRequestRejectionRequest;
import ma.atlasrh.dto.response.LeaveRequestResponse;
import ma.atlasrh.entity.Employee;
import ma.atlasrh.entity.LeaveRequest;
import ma.atlasrh.entity.LeaveType;
import ma.atlasrh.enums.LeaveRequestStatus;
import ma.atlasrh.exception.BadRequestException;
import ma.atlasrh.exception.ConflictException;
import ma.atlasrh.exception.ResourceNotFoundException;
import ma.atlasrh.mapper.LeaveRequestMapper;
import ma.atlasrh.repository.EmployeeRepository;
import ma.atlasrh.repository.LeaveRequestRepository;
import ma.atlasrh.repository.LeaveTypeRepository;
import ma.atlasrh.security.CurrentEmployee;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.EnumSet;
import java.util.Set;

@Service
@PreAuthorize("hasAnyRole('EMPLOYEE', 'MANAGER', 'RH')")
public class LeaveRequestService {

    private static final Set<LeaveRequestStatus> ACTIVE_STATUSES =
            EnumSet.of(LeaveRequestStatus.EN_ATTENTE, LeaveRequestStatus.APPROUVEE);

    private final LeaveRequestRepository leaveRequestRepository;
    private final LeaveTypeRepository leaveTypeRepository;
    private final EmployeeRepository employeeRepository;
    private final LeaveRequestMapper leaveRequestMapper;
    private final CurrentEmployee currentEmployee;

    public LeaveRequestService(LeaveRequestRepository leaveRequestRepository,
                               LeaveTypeRepository leaveTypeRepository,
                               EmployeeRepository employeeRepository,
                               LeaveRequestMapper leaveRequestMapper,
                               CurrentEmployee currentEmployee) {
        this.leaveRequestRepository = leaveRequestRepository;
        this.leaveTypeRepository = leaveTypeRepository;
        this.employeeRepository = employeeRepository;
        this.leaveRequestMapper = leaveRequestMapper;
        this.currentEmployee = currentEmployee;
    }

    @Transactional
    public LeaveRequestResponse create(LeaveRequestCreateRequest request) {
        Long employeeId = currentEmployee.id();
        Employee employee = employeeRepository.findById(employeeId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Employé introuvable avec l'id " + employeeId + "."));
        LeaveType leaveType = leaveTypeRepository.findById(request.leaveTypeId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Type de congé introuvable avec l'id " + request.leaveTypeId() + "."));

        if (request.endDate().isBefore(request.startDate())) {
            throw new BadRequestException("La date de fin ne peut pas être antérieure à la date de début.");
        }

        int numberOfDays = countBusinessDays(request.startDate(), request.endDate());
        if (numberOfDays == 0) {
            throw new BadRequestException("La période doit contenir au moins un jour ouvré.");
        }

        if (leaveRequestRepository.existsByEmployeeIdAndStatusInAndStartDateLessThanEqualAndEndDateGreaterThanEqual(
                employeeId, ACTIVE_STATUSES, request.endDate(), request.startDate())) {
            throw new ConflictException("La période demandée chevauche un congé actif de l'employé.");
        }

        long alreadyUsed = leaveRequestRepository.sumDaysByEmployeeAndLeaveTypeAndStatuses(
                employeeId, leaveType.getId(), ACTIVE_STATUSES);
        if (alreadyUsed + numberOfDays > leaveType.getDaysPerYear()) {
            throw new ConflictException("Le solde disponible pour ce type de congé est insuffisant.");
        }

        LeaveRequest leaveRequest = leaveRequestMapper.toEntity(request);
        leaveRequest.setEmployee(employee);
        leaveRequest.setLeaveType(leaveType);
        leaveRequest.setNumberOfDays(numberOfDays);
        leaveRequest.setStatus(LeaveRequestStatus.EN_ATTENTE);

        return leaveRequestMapper.toResponse(leaveRequestRepository.save(leaveRequest));
    }

    @Transactional(readOnly = true)
    public Page<LeaveRequestResponse> findMine(LeaveRequestStatus status, Pageable pageable) {
        Long employeeId = currentEmployee.id();
        if (!employeeRepository.existsById(employeeId)) {
            throw new ResourceNotFoundException(
                    "Employé introuvable avec l'id " + employeeId + ".");
        }

        Page<LeaveRequest> requests = status == null
                ? leaveRequestRepository.findByEmployeeId(employeeId, pageable)
                : leaveRequestRepository.findByEmployeeIdAndStatus(employeeId, status, pageable);

        return requests.map(leaveRequestMapper::toResponse);
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasAnyRole('MANAGER', 'RH')")
    public Page<LeaveRequestResponse> findPendingTeam(Pageable pageable) {
        Long managerId = currentEmployee.id();
        if (!employeeRepository.existsById(managerId)) {
            throw new ResourceNotFoundException(
                    "Manager introuvable avec l'id " + managerId + ".");
        }

        return leaveRequestRepository.findByTeamManagerIdAndStatus(
                        managerId, LeaveRequestStatus.EN_ATTENTE, pageable)
                .map(leaveRequestMapper::toResponse);
    }

    @Transactional
    public LeaveRequestResponse cancel(Long leaveRequestId) {
        LeaveRequest leaveRequest = leaveRequestRepository.findById(leaveRequestId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Demande de congé introuvable avec l'id " + leaveRequestId + "."));

        if (!currentEmployee.id().equals(leaveRequest.getEmployee().getId())) {
            throw new AccessDeniedException("Seul le propriétaire de la demande peut l'annuler.");
        }

        if (leaveRequest.getStatus() != LeaveRequestStatus.EN_ATTENTE) {
            throw new ConflictException(
                    "La demande ne peut être annulée que lorsqu'elle est en attente.");
        }

        leaveRequest.setStatus(LeaveRequestStatus.ANNULEE);
        return leaveRequestMapper.toResponse(leaveRequestRepository.save(leaveRequest));
    }

    @Transactional
    @PreAuthorize("hasRole('MANAGER')")
    public LeaveRequestResponse approve(Long leaveRequestId,
                                        LeaveRequestDecisionRequest decisionRequest) {
        String comment = decisionRequest == null ? null : decisionRequest.managerComment();
        return decide(leaveRequestId, LeaveRequestStatus.APPROUVEE, comment);
    }

    @Transactional
    @PreAuthorize("hasRole('MANAGER')")
    public LeaveRequestResponse reject(Long leaveRequestId,
                                      LeaveRequestRejectionRequest rejectionRequest) {
        return decide(leaveRequestId, LeaveRequestStatus.REFUSEE,
                rejectionRequest.comment());
    }

    private LeaveRequestResponse decide(Long leaveRequestId,
                                        LeaveRequestStatus decision,
                                        String comment) {
        LeaveRequest leaveRequest = leaveRequestRepository.findById(leaveRequestId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Demande de congé introuvable avec l'id " + leaveRequestId + "."));

        Employee employee = leaveRequest.getEmployee();
        if (!employee.isManagedBy(currentEmployee.id())) {
            throw new AccessDeniedException("Le manager n'est pas responsable de cet employé.");
        }

        if (leaveRequest.getStatus() != LeaveRequestStatus.EN_ATTENTE) {
            throw new ConflictException(
                    "La demande ne peut faire l'objet d'une nouvelle décision que lorsqu'elle est en attente.");
        }

        leaveRequest.setStatus(decision);
        leaveRequest.setManagerComment(comment);

        return leaveRequestMapper.toResponse(leaveRequestRepository.save(leaveRequest));
    }

    private int countBusinessDays(LocalDate startDate, LocalDate endDate) {
        int count = 0;
        for (LocalDate date = startDate; !date.isAfter(endDate); date = date.plusDays(1)) {
            DayOfWeek day = date.getDayOfWeek();
            if (day != DayOfWeek.SATURDAY && day != DayOfWeek.SUNDAY) {
                count++;
            }
        }
        return count;
    }
}

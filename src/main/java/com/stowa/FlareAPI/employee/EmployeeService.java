package com.stowa.FlareAPI.employee;

import com.stowa.FlareAPI.auth.AccountService;
import com.stowa.FlareAPI.department.DepartmentService;
import com.stowa.FlareAPI.role.Permission;
import java.util.Optional;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
class EmployeeService {

    private static final Set<String> SORTABLE_PROPERTIES =
            Set.of(
                    "id",
                    "firstName",
                    "lastName",
                    "email",
                    "phone",
                    "jobTitle",
                    "department.name",
                    "workLocation",
                    "hireDate",
                    "status");

    private static final Set<String> READ_ALL_AUTHORITIES =
            Set.of(
                    Permission.EMPLOYEES_READ_ALL.name(),
                    Permission.EMPLOYEES_WRITE.name(),
                    Permission.DEPARTMENTS_WRITE.name());

    private final EmployeeRepository employeeRepository;
    private final DepartmentService departmentService;
    private final AccountService accountService;

    Page<EmployeeResponse> search(
            String query,
            EmployeeStatus status,
            Integer departmentId,
            Pageable pageable,
            Authentication authentication) {
        if (pageable.getSort().stream()
                .anyMatch(order -> !SORTABLE_PROPERTIES.contains(order.getProperty()))) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Niepoprawny parametr sortowania");
        }
        var stableOrder =
                PageRequest.of(
                        pageable.getPageNumber(),
                        pageable.getPageSize(),
                        pageable.getSort().and(Sort.by("id")));
        if (canReadAll(authentication)) {
            return employeeRepository
                    .search(query.strip(), status, departmentId, stableOrder)
                    .map(EmployeeResponse::from);
        }
        var viewerEmployeeId = viewerEmployeeId(authentication);
        if (viewerEmployeeId.isEmpty()) {
            return Page.empty(stableOrder);
        }
        var visibleIds = employeeRepository.findSubtreeIds(viewerEmployeeId.get());
        if (visibleIds.isEmpty()) {
            return Page.empty(stableOrder);
        }
        return employeeRepository
                .searchIn(query.strip(), status, departmentId, visibleIds, stableOrder)
                .map(EmployeeResponse::from);
    }

    EmployeeResponse findById(Long id, Authentication authentication) {
        if (!canReadAll(authentication)) {
            var viewerEmployeeId = viewerEmployeeId(authentication);
            if (viewerEmployeeId.isEmpty()
                    || !employeeRepository.hasInManagerChain(id, viewerEmployeeId.get())) {
                throw new AccessDeniedException("Brak uprawnień do wykonania tej operacji");
            }
        }
        return employeeRepository
                .findWithDetailsById(id)
                .map(EmployeeResponse::from)
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND, "Nie znaleziono pracownika"));
    }

    private static boolean canReadAll(Authentication authentication) {
        return authentication.getAuthorities().stream()
                .anyMatch(authority -> READ_ALL_AUTHORITIES.contains(authority.getAuthority()));
    }

    private Optional<Long> viewerEmployeeId(Authentication authentication) {
        try {
            return accountService.findEmployeeId(Long.parseLong(authentication.getName()));
        } catch (NumberFormatException ignored) {
            return Optional.empty();
        }
    }

    @Transactional
    EmployeeResponse create(EmployeeRequest request) {
        var employee = new Employee();
        request.applyTo(
                employee,
                departmentService.getById(request.department().id()),
                resolveManager(request.manager(), null));
        return EmployeeResponse.from(employeeRepository.save(employee));
    }

    @Transactional
    EmployeeResponse update(Long id, EmployeeRequest request) {
        var employee = getById(id);
        request.applyTo(
                employee,
                departmentService.getById(request.department().id()),
                resolveManager(request.manager(), id));
        return EmployeeResponse.from(employee);
    }

    @Transactional
    void delete(Long id) {
        employeeRepository.delete(getById(id));
    }

    private Employee resolveManager(EmployeeReference reference, Long employeeId) {
        if (reference == null) {
            return null;
        }
        if (employeeId != null && employeeId.equals(reference.id())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Pracownik nie może być swoim własnym przełożonym");
        }
        var manager = getById(reference.id());
        if (employeeId != null
                && employeeRepository.hasInManagerChain(manager.getId(), employeeId)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Wybrany przełożony tworzy cykl w strukturze podległości");
        }
        return manager;
    }

    private Employee getById(Long id) {
        return employeeRepository
                .findById(id)
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND, "Nie znaleziono pracownika"));
    }
}

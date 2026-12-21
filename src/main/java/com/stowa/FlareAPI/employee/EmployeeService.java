package com.stowa.FlareAPI.employee;

import com.stowa.FlareAPI.department.DepartmentService;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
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

    private final EmployeeRepository employeeRepository;
    private final DepartmentService departmentService;

    Page<EmployeeResponse> search(
            String query, EmployeeStatus status, Integer departmentId, Pageable pageable) {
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
        return employeeRepository
                .search(query.strip(), status, departmentId, stableOrder)
                .map(EmployeeResponse::from);
    }

    EmployeeResponse findById(Long id) {
        return employeeRepository
                .findWithDetailsById(id)
                .map(EmployeeResponse::from)
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND, "Nie znaleziono pracownika"));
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

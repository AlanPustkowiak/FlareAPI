package com.stowa.FlareAPI.employee;

import com.stowa.FlareAPI.department.DepartmentService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.Set;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
class EmployeeService {

    private static final Set<String> SORTABLE_PROPERTIES = Set.of(
            "id", "name", "email", "phone", "jobTitle", "department.name", "workLocation", "hireDate", "status");

    private final EmployeeRepository employeeRepository;
    private final DepartmentService departmentService;

    Page<EmployeeResponse> search(String query, EmployeeStatus status, Integer departmentId, Pageable pageable) {
        if (pageable.getSort().stream().anyMatch(order -> !SORTABLE_PROPERTIES.contains(order.getProperty()))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Niepoprawny parametr sortowania");
        }
        return employeeRepository.search(query.strip(), status, departmentId, pageable).map(EmployeeResponse::from);
    }

    EmployeeResponse findById(Long id) {
        return EmployeeResponse.from(getById(id));
    }

    @Transactional
    EmployeeResponse create(EmployeeRequest request) {
        var employee = new Employee();
        request.applyTo(employee, departmentService.getById(request.department().id()));
        return EmployeeResponse.from(employeeRepository.save(employee));
    }

    @Transactional
    EmployeeResponse update(Long id, EmployeeRequest request) {
        var employee = getById(id);
        request.applyTo(employee, departmentService.getById(request.department().id()));
        return EmployeeResponse.from(employee);
    }

    @Transactional
    void delete(Long id) {
        employeeRepository.delete(getById(id));
    }

    private Employee getById(Long id) {
        return employeeRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Nie znaleziono pracownika"));
    }
}

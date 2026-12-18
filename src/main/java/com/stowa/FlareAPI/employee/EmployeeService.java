package com.stowa.FlareAPI.employee;

import com.stowa.FlareAPI.department.DepartmentService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
class EmployeeService {

    private final EmployeeRepository employeeRepository;
    private final DepartmentService departmentService;

    List<EmployeeResponse> findAll() {
        return toResponses(employeeRepository.findAll());
    }

    EmployeeResponse findById(Long id) {
        return EmployeeResponse.from(getById(id));
    }

    List<EmployeeResponse> findByDepartment(Integer departmentId) {
        departmentService.getById(departmentId);
        return toResponses(employeeRepository.findByDepartmentId(departmentId));
    }

    List<EmployeeResponse> findByStatus(EmployeeStatus status) {
        return toResponses(employeeRepository.findByStatus(status));
    }

    List<EmployeeResponse> findHiredBetween(LocalDate startDate, LocalDate endDate) {
        return toResponses(employeeRepository.findByHireDateBetween(startDate, endDate));
    }

    List<EmployeeResponse> search(String query) {
        return query.isBlank() ? findAll() : toResponses(employeeRepository.search(query.strip()));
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

    private static List<EmployeeResponse> toResponses(List<Employee> employees) {
        return employees.stream().map(EmployeeResponse::from).toList();
    }
}

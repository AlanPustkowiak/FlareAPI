package com.stowa.FlareAPI.department;

import com.stowa.FlareAPI.employee.Employee;
import com.stowa.FlareAPI.employee.EmployeeReference;
import com.stowa.FlareAPI.employee.EmployeeRepository;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class DepartmentService {

    private final DepartmentRepository departmentRepository;
    private final EmployeeRepository employeeRepository;

    public List<DepartmentResponse> findAll() {
        return departmentRepository.findAll().stream().map(DepartmentResponse::from).toList();
    }

    public DepartmentResponse findById(Integer id) {
        return DepartmentResponse.from(getById(id));
    }

    @Transactional
    public DepartmentResponse create(DepartmentRequest request) {
        var department = new Department();
        request.applyTo(department, resolveHead(request.head()));
        return DepartmentResponse.from(departmentRepository.save(department));
    }

    @Transactional
    public DepartmentResponse update(Integer id, DepartmentRequest request) {
        var department = getById(id);
        request.applyTo(department, resolveHead(request.head()));
        return DepartmentResponse.from(department);
    }

    @Transactional
    public void delete(Integer id) {
        departmentRepository.delete(getById(id));
    }

    public Department getById(Integer id) {
        return departmentRepository
                .findById(id)
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND, "Nie znaleziono departamentu"));
    }

    private Employee resolveHead(EmployeeReference reference) {
        if (reference == null) {
            return null;
        }
        return employeeRepository
                .findById(reference.id())
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND, "Nie znaleziono pracownika"));
    }
}

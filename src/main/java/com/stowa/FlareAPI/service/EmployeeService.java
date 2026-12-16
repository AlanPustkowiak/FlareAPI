package com.stowa.FlareAPI.service;

import com.stowa.FlareAPI.exception.DepartmentNotFoundException;
import com.stowa.FlareAPI.exception.EmployeeNotFoundException;
import com.stowa.FlareAPI.model.dto.EmployeeDTO;
import com.stowa.FlareAPI.model.entity.Department;
import com.stowa.FlareAPI.model.entity.Employee;
import com.stowa.FlareAPI.repository.DepartmentRepository;
import com.stowa.FlareAPI.repository.EmployeeRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.stream.Collectors;

@Service
public class EmployeeService {
    private final EmployeeRepository employeeRepository;
    private final DepartmentRepository departmentRepository;

    @Autowired
    public EmployeeService(EmployeeRepository employeeRepository, DepartmentRepository departmentRepository) {
        this.employeeRepository = employeeRepository;
        this.departmentRepository = departmentRepository;
    }

    public EmployeeDTO addEmployee(EmployeeDTO employeeDTO) {
        Employee employee = employeeDTO.toEntity();
        if (employee.getDepartment() != null && employee.getDepartment().getId() != null) {
            Department department = departmentRepository.findById(employee.getDepartment().getId())
                    .orElseThrow(() -> new DepartmentNotFoundException("Nie znaleziono departamentu"));
            employee.setDepartment(department);
        }
        Employee savedEmployee = employeeRepository.save(employee);
        return new EmployeeDTO(savedEmployee);
    }

    public List<EmployeeDTO> findAllEmployees() {
        return employeeRepository.findAll()
                .stream()
                .map(EmployeeDTO::new)
                .collect(Collectors.toList());
    }

    public EmployeeDTO updateEmployee(EmployeeDTO employeeDTO) {
        findEmployeeById(employeeDTO.getId());
        Employee employee = employeeDTO.toEntity();
        if (employee.getDepartment() != null && employee.getDepartment().getId() != null) {
            Department department = departmentRepository.findById(employee.getDepartment().getId())
                    .orElseThrow(() -> new DepartmentNotFoundException("Nie znaleziono departamentu o id " + employee.getDepartment().getId()));
            employee.setDepartment(department);
        }
        Employee updatedEmployee = employeeRepository.save(employee);
        return new EmployeeDTO(updatedEmployee);
    }

    public EmployeeDTO findEmployeeById(Long id){
        Employee employee =  employeeRepository.findEmployeeById(id)
                .orElseThrow((() -> new EmployeeNotFoundException("User by id " + id + " was not found")));
        return new EmployeeDTO(employee);
    }

    @Transactional
    public void deleteEmployee(Long id) {
        findEmployeeById(id);
        employeeRepository.deleteEmployeeById(id);
    }

    public List<EmployeeDTO> findEmployeesByDepartment(Integer departmentId){
        departmentRepository.findById(departmentId)
                .orElseThrow(() -> new DepartmentNotFoundException("Nie znaleziono takiego departamentu"));
        return toDtos(employeeRepository.findByDepartmentId(departmentId));
    }

    public List<EmployeeDTO> findEmployeesByStatus(Employee.EmployeeStatus status){
        return toDtos(employeeRepository.findByStatus(status));
    }

    public List<EmployeeDTO> findEmployeesHiredBetween(LocalDate startDate, LocalDate endDate){
        return toDtos(employeeRepository.findByHireDateBetween(startDate, endDate));
    }

    public List<EmployeeDTO> searchEmployees(String query){
        if (query == null || query.trim().isEmpty()){
            return findAllEmployees();
        }
        return toDtos(employeeRepository.search(query.trim()));
    }

    private static List<EmployeeDTO> toDtos(List<Employee> employees) {
        return employees.stream()
                .map(EmployeeDTO::new)
                .toList();
    }
}

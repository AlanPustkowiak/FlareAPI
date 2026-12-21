package com.stowa.FlareAPI.employee;

import com.stowa.FlareAPI.department.DepartmentResponse;
import java.time.LocalDate;

public record EmployeeResponse(
        Long id,
        String firstName,
        String lastName,
        String email,
        String phone,
        String jobTitle,
        LocalDate dateOfBirth,
        DepartmentResponse department,
        EmployeeSummary manager,
        String workLocation,
        LocalDate hireDate,
        EmployeeStatus status) {

    static EmployeeResponse from(Employee employee) {
        return new EmployeeResponse(
                employee.getId(),
                employee.getFirstName(),
                employee.getLastName(),
                employee.getEmail(),
                employee.getPhone(),
                employee.getJobTitle(),
                employee.getDateOfBirth(),
                DepartmentResponse.from(employee.getDepartment()),
                EmployeeSummary.from(employee.getManager()),
                employee.getWorkLocation(),
                employee.getHireDate(),
                employee.getStatus());
    }
}

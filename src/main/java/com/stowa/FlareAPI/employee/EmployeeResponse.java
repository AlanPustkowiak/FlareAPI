package com.stowa.FlareAPI.employee;

import com.stowa.FlareAPI.department.DepartmentResponse;

import java.time.LocalDate;

public record EmployeeResponse(
        Long id,
        String name,
        String email,
        String phone,
        String jobTitle,
        LocalDate dateOfBirth,
        DepartmentResponse department,
        String workLocation,
        LocalDate hireDate,
        EmployeeStatus status) {

    static EmployeeResponse from(Employee employee) {
        return new EmployeeResponse(
                employee.getId(),
                employee.getName(),
                employee.getEmail(),
                employee.getPhone(),
                employee.getJobTitle(),
                employee.getDateOfBirth(),
                DepartmentResponse.from(employee.getDepartment()),
                employee.getWorkLocation(),
                employee.getHireDate(),
                employee.getStatus());
    }
}

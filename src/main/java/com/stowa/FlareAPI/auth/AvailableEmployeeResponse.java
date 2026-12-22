package com.stowa.FlareAPI.auth;

import com.stowa.FlareAPI.employee.Employee;

record AvailableEmployeeResponse(
        Long id, String firstName, String lastName, String email, String jobTitle) {

    static AvailableEmployeeResponse from(Employee employee) {
        return new AvailableEmployeeResponse(
                employee.getId(),
                employee.getFirstName(),
                employee.getLastName(),
                employee.getEmail(),
                employee.getJobTitle());
    }
}

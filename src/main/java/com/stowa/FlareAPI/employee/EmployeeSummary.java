package com.stowa.FlareAPI.employee;

public record EmployeeSummary(Long id, String firstName, String lastName, String jobTitle) {

    public static EmployeeSummary from(Employee employee) {
        return employee == null
                ? null
                : new EmployeeSummary(
                        employee.getId(),
                        employee.getFirstName(),
                        employee.getLastName(),
                        employee.getJobTitle());
    }
}

package com.stowa.FlareAPI.department;

import com.stowa.FlareAPI.employee.EmployeeSummary;

public record DepartmentResponse(
        Integer id, String name, String description, EmployeeSummary head) {

    public static DepartmentResponse from(Department department) {
        return new DepartmentResponse(
                department.getId(),
                department.getName(),
                department.getDescription(),
                EmployeeSummary.from(department.getHead()));
    }
}

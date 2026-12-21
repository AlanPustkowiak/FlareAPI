package com.stowa.FlareAPI.department;

import com.stowa.FlareAPI.employee.Employee;
import com.stowa.FlareAPI.employee.EmployeeReference;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;

public record DepartmentRequest(
        @NotBlank(message = "Nazwa departamentu jest wymagana") String name,
        String description,
        @Valid EmployeeReference head) {

    void applyTo(Department department, Employee head) {
        department.setName(name);
        department.setDescription(description);
        department.setHead(head);
    }
}

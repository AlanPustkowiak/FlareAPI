package com.stowa.FlareAPI.department;

import jakarta.validation.constraints.NotBlank;

public record DepartmentRequest(
        @NotBlank(message = "Nazwa departamentu jest wymagana") String name,
        String description) {

    void applyTo(Department department) {
        department.setName(name);
        department.setDescription(description);
    }
}

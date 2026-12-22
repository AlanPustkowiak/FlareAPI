package com.stowa.FlareAPI.role;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.Set;

record RoleRequest(
        @NotBlank(message = "Nazwa roli jest wymagana")
                @Size(max = 100, message = "Nazwa roli może mieć maksymalnie 100 znaków")
                String name,
        @Size(max = 500, message = "Opis może mieć maksymalnie 500 znaków") String description,
        @NotNull(message = "Lista uprawnień jest wymagana")
                Set<@NotNull(message = "Niepoprawne uprawnienie") Permission> permissions) {

    void applyTo(Role role) {
        role.setName(name.strip());
        role.setDescription(
                description == null || description.isBlank() ? null : description.strip());
        role.getPermissions().clear();
        role.getPermissions().addAll(permissions);
    }
}

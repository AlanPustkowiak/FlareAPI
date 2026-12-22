package com.stowa.FlareAPI.auth;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.Set;

record CreateAccountRequest(
        @NotNull(message = "Wybierz pracownika") Long employeeId,
        @NotEmpty(message = "Wybierz co najmniej jedną rolę")
                Set<@NotNull(message = "Niepoprawna rola") Long> roleIds,
        @NotBlank(message = "Podaj hasło tymczasowe")
                @Size(min = 12, message = "Hasło tymczasowe musi mieć co najmniej 12 znaków")
                String temporaryPassword) {}

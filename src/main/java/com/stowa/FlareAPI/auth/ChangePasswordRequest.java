package com.stowa.FlareAPI.auth;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ChangePasswordRequest(
        @NotBlank(message = "Podaj obecne hasło") String currentPassword,
        @NotNull(message = "Podaj nowe hasło")
                @Size(min = 12, message = "Nowe hasło musi mieć co najmniej 12 znaków")
                String newPassword) {}

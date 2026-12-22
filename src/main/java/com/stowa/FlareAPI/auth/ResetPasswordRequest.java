package com.stowa.FlareAPI.auth;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

record ResetPasswordRequest(
        @NotBlank(message = "Podaj hasło tymczasowe")
                @Size(min = 12, message = "Hasło tymczasowe musi mieć co najmniej 12 znaków")
                String temporaryPassword) {}

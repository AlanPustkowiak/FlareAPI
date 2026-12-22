package com.stowa.FlareAPI.auth;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.util.Set;

record UpdateAccountRequest(
        @NotEmpty(message = "Wybierz co najmniej jedną rolę")
                Set<@NotNull(message = "Niepoprawna rola") Long> roleIds,
        boolean enabled) {}

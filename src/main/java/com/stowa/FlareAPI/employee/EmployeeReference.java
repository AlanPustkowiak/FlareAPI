package com.stowa.FlareAPI.employee;

import jakarta.validation.constraints.NotNull;

public record EmployeeReference(@NotNull(message = "Wybierz pracownika") Long id) {}

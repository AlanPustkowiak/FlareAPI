package com.stowa.FlareAPI.employee;

import com.stowa.FlareAPI.department.Department;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Past;

import java.time.LocalDate;

public record EmployeeRequest(
        @NotBlank(message = "Imię i nazwisko są wymagane") String name,
        @NotBlank(message = "Email jest wymagany") @Email(message = "Niepoprawny format adresu email") String email,
        String phone,
        @NotBlank(message = "Stanowisko jest wymagane") String jobTitle,
        @Past(message = "Data urodzenia musi być w przeszłości") LocalDate dateOfBirth,
        @NotNull(message = "Departament jest wymagany") @Valid DepartmentReference department,
        String workLocation,
        LocalDate hireDate,
        @NotNull(message = "Status jest wymagany") EmployeeStatus status) {

    public record DepartmentReference(@NotNull(message = "Departament jest wymagany") Integer id) {}

    void applyTo(Employee employee, Department department) {
        employee.setName(name);
        employee.setEmail(email);
        employee.setPhone(phone);
        employee.setJobTitle(jobTitle);
        employee.setDateOfBirth(dateOfBirth);
        employee.setDepartment(department);
        employee.setWorkLocation(workLocation);
        employee.setHireDate(hireDate);
        employee.setStatus(status);
    }
}

package com.stowa.FlareAPI.employee;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.data.web.PagedModel;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/employees")
@RequiredArgsConstructor
class EmployeeController {

    private final EmployeeService employeeService;

    @GetMapping
    PagedModel<EmployeeResponse> search(
            @RequestParam(defaultValue = "") String query,
            @RequestParam(required = false) EmployeeStatus status,
            @RequestParam(required = false) Integer departmentId,
            @PageableDefault(
                            size = 20,
                            sort = {"lastName", "firstName"})
                    Pageable pageable,
            Authentication authentication) {
        return new PagedModel<>(
                employeeService.search(query, status, departmentId, pageable, authentication));
    }

    @GetMapping("/{id}")
    EmployeeResponse findById(@PathVariable Long id, Authentication authentication) {
        return employeeService.findById(id, authentication);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('EMPLOYEES_WRITE')")
    EmployeeResponse create(@Valid @RequestBody EmployeeRequest request) {
        return employeeService.create(request);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('EMPLOYEES_WRITE')")
    EmployeeResponse update(@PathVariable Long id, @Valid @RequestBody EmployeeRequest request) {
        return employeeService.update(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAuthority('EMPLOYEES_WRITE')")
    void delete(@PathVariable Long id) {
        employeeService.delete(id);
    }
}

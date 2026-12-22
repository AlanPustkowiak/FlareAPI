package com.stowa.FlareAPI.role;

import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
class RoleController {

    private final RoleService roleService;

    @GetMapping("/permissions")
    @PreAuthorize("hasAuthority('ROLES_MANAGE')")
    List<PermissionResponse> permissions() {
        return roleService.permissions();
    }

    @GetMapping("/roles")
    @PreAuthorize("hasAnyAuthority('ROLES_MANAGE', 'ACCOUNTS_MANAGE', 'PASSWORDS_RESET')")
    List<RoleResponse> findAll() {
        return roleService.findAll();
    }

    @GetMapping("/roles/{id}")
    @PreAuthorize("hasAuthority('ROLES_MANAGE')")
    RoleResponse findById(@PathVariable Long id) {
        return roleService.findById(id);
    }

    @PostMapping("/roles")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('ROLES_MANAGE')")
    RoleResponse create(@Valid @RequestBody RoleRequest request) {
        return roleService.create(request);
    }

    @PutMapping("/roles/{id}")
    @PreAuthorize("hasAuthority('ROLES_MANAGE')")
    RoleResponse update(@PathVariable Long id, @Valid @RequestBody RoleRequest request) {
        return roleService.update(id, request);
    }

    @DeleteMapping("/roles/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAuthority('ROLES_MANAGE')")
    void delete(@PathVariable Long id) {
        roleService.delete(id);
    }
}

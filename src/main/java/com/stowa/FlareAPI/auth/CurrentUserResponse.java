package com.stowa.FlareAPI.auth;

import com.stowa.FlareAPI.role.Permission;
import com.stowa.FlareAPI.role.Role;
import java.util.List;

public record CurrentUserResponse(
        Long id,
        String firstName,
        List<String> roles,
        List<Permission> permissions,
        boolean mustChangePassword) {

    static CurrentUserResponse from(UserAccount account) {
        var firstName =
                account.getEmployee() == null
                        ? "Administrator"
                        : account.getEmployee().getFirstName();
        var roles =
                account.getRoles().stream()
                        .map(Role::getName)
                        .sorted(String.CASE_INSENSITIVE_ORDER)
                        .toList();
        return new CurrentUserResponse(
                account.getId(),
                firstName,
                roles,
                account.effectivePermissions(),
                account.isMustChangePassword());
    }
}

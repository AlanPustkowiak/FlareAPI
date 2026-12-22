package com.stowa.FlareAPI.auth;

import com.stowa.FlareAPI.employee.EmployeeSummary;
import com.stowa.FlareAPI.role.Role;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;

record AccountResponse(
        Long id,
        EmployeeSummary employee,
        String email,
        List<RoleSummary> roles,
        boolean enabled,
        boolean mustChangePassword,
        boolean locked,
        Instant lastLoginAt) {

    record RoleSummary(Long id, String name, boolean systemAdmin) {
        static RoleSummary from(Role role) {
            return new RoleSummary(role.getId(), role.getName(), role.isSystemAdmin());
        }
    }

    static AccountResponse from(UserAccount account) {
        var roles =
                account.getRoles().stream()
                        .sorted(
                                Comparator.comparing(Role::isSystemAdmin)
                                        .reversed()
                                        .thenComparing(
                                                Role::getName, String.CASE_INSENSITIVE_ORDER))
                        .map(RoleSummary::from)
                        .toList();
        var locked =
                account.getLockedUntil() != null && account.getLockedUntil().isAfter(Instant.now());
        return new AccountResponse(
                account.getId(),
                EmployeeSummary.from(account.getEmployee()),
                account.getLogin(),
                roles,
                account.isEnabled(),
                account.isMustChangePassword(),
                locked,
                account.getLastLoginAt());
    }
}

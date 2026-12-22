package com.stowa.FlareAPI.role;

import java.util.List;

record RoleResponse(
        Long id,
        String name,
        String description,
        boolean systemAdmin,
        List<Permission> permissions,
        long accountCount) {

    static RoleResponse from(Role role, long accountCount) {
        var permissions = role.effectivePermissions().stream().sorted().toList();
        return new RoleResponse(
                role.getId(),
                role.getName(),
                role.getDescription(),
                role.isSystemAdmin(),
                permissions,
                accountCount);
    }
}

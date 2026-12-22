package com.stowa.FlareAPI.role;

record PermissionResponse(Permission code, String group, String label, String description) {

    static PermissionResponse from(Permission permission) {
        return new PermissionResponse(
                permission, permission.group(), permission.label(), permission.description());
    }
}

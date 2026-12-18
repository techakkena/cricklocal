package com.cricklocal.dto;

import com.cricklocal.entity.PermissionAction;

public record RoleDefaultPermissionRequest(
        String moduleKey,
        PermissionAction action,
        Boolean allowed
) {
}

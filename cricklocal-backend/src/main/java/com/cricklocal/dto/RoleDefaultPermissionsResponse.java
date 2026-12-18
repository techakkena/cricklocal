package com.cricklocal.dto;

import com.cricklocal.entity.UserRole;

import java.util.List;

public record RoleDefaultPermissionsResponse(
        UserRole role,
        List<PermissionItemResponse> permissions
) {
}

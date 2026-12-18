package com.cricklocal.dto;

import com.cricklocal.entity.UserRole;

public record WithdrawAdminRequest(UserRole targetRole) {
}

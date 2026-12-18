package com.cricklocal.dto;

public record AdminUserCandidateResponse(
        Long userId,
        String displayName,
        String email,
        String role
) {}

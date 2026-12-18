package com.cricklocal.dto;

import jakarta.validation.constraints.NotNull;

public class RetireHurtRequest {

    @NotNull(message = "The retiring batter is required")
    private Long retiredPlayerId;

    @NotNull(message = "A replacement batter is required")
    private Long replacementPlayerId;

    public Long getRetiredPlayerId() {
        return retiredPlayerId;
    }

    public void setRetiredPlayerId(Long retiredPlayerId) {
        this.retiredPlayerId = retiredPlayerId;
    }

    public Long getReplacementPlayerId() {
        return replacementPlayerId;
    }

    public void setReplacementPlayerId(Long replacementPlayerId) {
        this.replacementPlayerId = replacementPlayerId;
    }
}

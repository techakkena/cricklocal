package com.cricklocal.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class AbandonMatchRequest {

    @NotBlank(message = "Please provide a reason for abandoning the match.")

    @Size(
        min = 10,
        max = 1000,
        message = "The explanation must contain between 10 and 1000 characters."
    )
    private String reason;

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }
}
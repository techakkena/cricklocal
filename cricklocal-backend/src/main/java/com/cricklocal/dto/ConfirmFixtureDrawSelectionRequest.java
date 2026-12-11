package com.cricklocal.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record ConfirmFixtureDrawSelectionRequest(
        @NotNull
        @Positive
        Long drawPoolOptionId
) {
}
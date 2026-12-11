package com.cricklocal.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;

public record UpdateSeriesFixtureScheduleRequest(

        @NotNull(message = "Scheduled date and time are required")
        Instant scheduledAt,

        @Size(max = 150, message = "Venue cannot exceed 150 characters")
        String venue

) {
}
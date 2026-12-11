package com.cricklocal.dto;

public record SeriesStageResponse(
        Long id,
        Integer stageNumber,
        String name
) {}
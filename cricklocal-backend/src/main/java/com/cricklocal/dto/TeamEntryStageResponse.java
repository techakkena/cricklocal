package com.cricklocal.dto;

public record TeamEntryStageResponse(
        Long seriesId,
        Long teamId,
        String teamName,
        Long entryStageId,
        Integer entryStageNumber,
        String entryStageName
) {}
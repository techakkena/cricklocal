package com.cricklocal.dto;

import java.util.List;

public record PublicWorkspaceRosterResponse(
        String workspaceName,
        List<PublicTeamRosterResponse> teams
) {
}

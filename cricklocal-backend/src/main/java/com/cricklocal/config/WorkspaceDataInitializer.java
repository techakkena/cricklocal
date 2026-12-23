package com.cricklocal.config;

import com.cricklocal.service.WorkspaceService;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/**
 * Performs the legacy workspace backfill at startup. Existing managers remain
 * in the CMR workspace, independent PLAYER accounts are isolated, and invited
 * players stay attached to the workspace of their linked Player record.
 */
@Component
public class WorkspaceDataInitializer implements ApplicationRunner {

    private final WorkspaceService workspaceService;

    public WorkspaceDataInitializer(WorkspaceService workspaceService) {
        this.workspaceService = workspaceService;
    }

    @Override
    public void run(ApplicationArguments args) {
        workspaceService.backfillExistingUsersIntoLegacyWorkspace();
    }
}

package com.cricklocal.config;

import com.cricklocal.service.WorkspaceService;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/**
 * Assigns all accounts that predate workspace isolation to the existing
 * CricketLocal community workspace. Accounts created after startup receive
 * their own workspace during Google registration.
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

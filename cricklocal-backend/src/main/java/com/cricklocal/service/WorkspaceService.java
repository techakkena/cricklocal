package com.cricklocal.service;

import com.cricklocal.entity.*;
import com.cricklocal.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class WorkspaceService {

    public static final String LEGACY_WORKSPACE_NAME = "CMR Cricket Club";

    private final WorkspaceRepository workspaceRepository;
    private final UserRepository userRepository;

    public WorkspaceService(
            WorkspaceRepository workspaceRepository,
            UserRepository userRepository) {
        this.workspaceRepository = workspaceRepository;
        this.userRepository = userRepository;
    }

    @Transactional
    public Workspace createPersonalWorkspace(User user) {
        if (user == null) {
            throw new IllegalArgumentException("User is required to create a workspace");
        }
        if (user.getWorkspace() != null) {
            return user.getWorkspace();
        }

        Workspace workspace = new Workspace();
        workspace.setName(buildPersonalWorkspaceName(user));
        workspace.setPersonal(true);
        Workspace saved = workspaceRepository.save(workspace);

        user.setWorkspace(saved);
        userRepository.save(user);
        return saved;
    }

    @Transactional
    public void linkUserToWorkspace(User user, Workspace workspace) {
        if (user == null || workspace == null) {
            return;
        }
        user.setWorkspace(workspace);
        userRepository.save(user);
    }

    @Transactional
    public Workspace getOrCreateLegacyWorkspace() {
        return workspaceRepository.findFirstByName(LEGACY_WORKSPACE_NAME)
                .orElseGet(() -> {
                    Workspace workspace = new Workspace();
                    workspace.setName(LEGACY_WORKSPACE_NAME);
                    workspace.setPersonal(false);
                    return workspaceRepository.save(workspace);
                });
    }

    @Transactional
    public void backfillExistingUsersIntoLegacyWorkspace() {
        Workspace legacyWorkspace = getOrCreateLegacyWorkspace();
        for (User user : userRepository.findAll()) {
            if (user.getWorkspace() == null) {
                user.setWorkspace(legacyWorkspace);
            }
        }
        userRepository.saveAll(userRepository.findAll().stream()
                .filter(user -> user.getWorkspace() == null)
                .toList());
        // Save the managed instances after assigning the workspace.
        userRepository.flush();
    }

    private String buildPersonalWorkspaceName(User user) {
        String displayName = user.getDisplayName();
        if (displayName == null || displayName.isBlank()) {
            displayName = user.getEmail() == null ? "New User" : user.getEmail();
        }
        return displayName.trim() + "'s Workspace";
    }
}

package com.cricklocal.service;

import com.cricklocal.entity.*;
import com.cricklocal.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

@Service
public class WorkspaceService {

    public static final String LEGACY_WORKSPACE_NAME = "CMR Cricket Club";

    private final WorkspaceRepository workspaceRepository;
    private final UserRepository userRepository;
    private final JdbcTemplate jdbcTemplate;

    public WorkspaceService(
            WorkspaceRepository workspaceRepository,
            UserRepository userRepository,
            JdbcTemplate jdbcTemplate) {
        this.workspaceRepository = workspaceRepository;
        this.userRepository = userRepository;
        this.jdbcTemplate = jdbcTemplate;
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

    /**
     * Backward-compatible assignment for accounts that predate workspace
     * isolation. Reuses the already-loaded user so the assignment participates
     * in the caller's transaction. A REQUIRES_NEW lookup would not see users
     * created in an uncommitted registration/request transaction.
     */
    @Transactional
    public Workspace ensureLegacyWorkspaceForUser(User user) {
        if (user == null) {
            throw new IllegalArgumentException("User is required for legacy workspace assignment");
        }
        if (user.getWorkspace() != null) {
            return user.getWorkspace();
        }

        Workspace legacyWorkspace = getOrCreateLegacyWorkspace();
        user.setWorkspace(legacyWorkspace);
        userRepository.save(user);
        return legacyWorkspace;
    }

    /**
     * ID-based variant retained for callers that do not already have the user loaded.
     */
    @Transactional
    public Workspace ensureLegacyWorkspaceForUser(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("User not found"));
        return ensureLegacyWorkspaceForUser(user);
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
        java.util.List<User> existingUsers = userRepository.findAll();
        for (User user : existingUsers) {
            if (user.getWorkspace() == null) {
                user.setWorkspace(legacyWorkspace);
            }
        }
        userRepository.saveAll(existingUsers);
        userRepository.flush();

        // Legacy records created before Spring Data auditing was enabled can
        // have a null created_by_user_id. Attribute those pre-existing rows
        // to the legacy workspace owner so they remain visible to existing
        // CMR members, but never to newly-created personal workspaces.
        User legacyOwner = existingUsers.stream()
                .filter(user -> user.getRole() == UserRole.SUPER_ADMIN)
                .findFirst()
                .orElseGet(() -> existingUsers.stream()
                        .filter(user -> user.getRole() == UserRole.ADMIN)
                        .findFirst()
                        .orElse(existingUsers.isEmpty() ? null : existingUsers.get(0)));

        if (legacyOwner != null) {
            String[] legacyTables = {"teams", "players", "series", "matches"};
            for (String table : legacyTables) {
                jdbcTemplate.update(
                        "UPDATE " + table + " SET created_by_user_id = ? "
                                + "WHERE created_by_user_id IS NULL",
                        legacyOwner.getId());

                // Snapshot each existing record into its creator's workspace.
                // This keeps record ownership stable if the creator later
                // accepts an invitation and changes their current workspace.
                jdbcTemplate.update(
                        "UPDATE " + table
                                + " SET workspace_id = ("
                                + "SELECT users.workspace_id FROM users "
                                + "WHERE users.id = " + table + ".created_by_user_id) "
                                + "WHERE created_by_user_id IS NOT NULL "
                                + "AND workspace_id IS NULL");
            }
        }
    }

    private String buildPersonalWorkspaceName(User user) {
        String displayName = user.getDisplayName();
        if (displayName == null || displayName.isBlank()) {
            displayName = user.getEmail() == null ? "New User" : user.getEmail();
        }
        return displayName.trim() + "'s Workspace";
    }
}

package com.cricklocal.service;

import com.cricklocal.entity.*;
import com.cricklocal.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;

@Service
public class WorkspaceService {

    public static final String LEGACY_WORKSPACE_NAME = "CMR Cricket Club";

    private final WorkspaceRepository workspaceRepository;
    private final UserRepository userRepository;
    private final PlayerRepository playerRepository;
    private final JdbcTemplate jdbcTemplate;
    private final String superAdminEmail;

    @Autowired
    public WorkspaceService(
            WorkspaceRepository workspaceRepository,
            UserRepository userRepository,
            PlayerRepository playerRepository,
            JdbcTemplate jdbcTemplate,
            @Value("${app.security.super-admin-email:}") String superAdminEmail) {
        this.workspaceRepository = workspaceRepository;
        this.userRepository = userRepository;
        this.playerRepository = playerRepository;
        this.jdbcTemplate = jdbcTemplate;
        this.superAdminEmail = superAdminEmail;
    }

    // Retained for existing focused unit tests and callers that do not need
    // the configured Super Admin email.
    public WorkspaceService(
            WorkspaceRepository workspaceRepository,
            UserRepository userRepository,
            PlayerRepository playerRepository,
            JdbcTemplate jdbcTemplate) {
        this(workspaceRepository, userRepository, playerRepository, jdbcTemplate, "");
    }

    /**
     * Ensures that an independent account has its own workspace.
     * An existing personal workspace is preserved, while a shared legacy
     * workspace is not retained by an independent, unlinked PLAYER account.
     */
    @Transactional
    public Workspace createPersonalWorkspace(User user) {
        if (user == null) {
            throw new IllegalArgumentException("User is required to create a workspace");
        }
        if (user.getWorkspace() != null
                && Boolean.TRUE.equals(user.getWorkspace().getPersonal())) {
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
     * Assigns a safe default workspace to an account that has not yet been
     * assigned one. A persisted Player link is authoritative for invited
     * accounts. Otherwise independent PLAYER accounts receive a personal
     * workspace, while manager accounts retain the shared legacy CMR scope.
     */
    @Transactional
    public Workspace ensureDefaultWorkspaceForUser(User user) {
        if (user == null) {
            throw new IllegalArgumentException("User is required to assign a workspace");
        }
        if (user.getWorkspace() != null) {
            return user.getWorkspace();
        }
        if (Boolean.TRUE.equals(user.getDemoAccount())) {
            Workspace demoWorkspace = getPublicDemoWorkspace();
            user.setWorkspace(demoWorkspace);
            userRepository.save(user);
            return demoWorkspace;
        }

        Player linkedPlayer = playerRepository.findByUser(user).orElse(null);
        if (linkedPlayer != null) {
            Workspace targetWorkspace = linkedPlayer.getWorkspace();
            if (targetWorkspace == null && linkedPlayer.getCreatedBy() != null) {
                targetWorkspace = linkedPlayer.getCreatedBy().getWorkspace();
            }
            if (targetWorkspace == null) {
                targetWorkspace = getOrCreateLegacyWorkspace();
            }
            user.setWorkspace(targetWorkspace);
            userRepository.save(user);
            return targetWorkspace;
        }

        if (user.getRole() == UserRole.PLAYER) {
            return createPersonalWorkspace(user);
        }

        Workspace legacyWorkspace = getOrCreateLegacyWorkspace();
        user.setWorkspace(legacyWorkspace);
        userRepository.save(user);
        return legacyWorkspace;
    }

    public static final String DEMO_WORKSPACE_NAME = "CricketLocal Public Demo";

    @Transactional
    public Workspace getOrCreateDemoWorkspace() {
        return workspaceRepository.findFirstByName(DEMO_WORKSPACE_NAME)
                .orElseGet(() -> {
                    Workspace workspace = new Workspace();
                    workspace.setName(DEMO_WORKSPACE_NAME);
                    workspace.setPersonal(false);
                    return workspaceRepository.save(workspace);
                });
    }

    /**
     * Public demo visitors get the same live cricket workspace as the configured
     * Super Admin, but a separate security filter makes their session read-only.
     * This avoids stale copied data and prevents public writes to production records.
     */
    @Transactional
    public Workspace getPublicDemoWorkspace() {
        User superAdmin = null;
        if (superAdminEmail != null && !superAdminEmail.isBlank()) {
            User configuredUser = userRepository
                    .findByEmail(superAdminEmail.trim().toLowerCase())
                    .orElse(null);
            if (isActiveSuperAdmin(configuredUser)) {
                superAdmin = configuredUser;
            }
        }

        if (superAdmin == null) {
            superAdmin = userRepository
                    .findAllByRoleAndActiveTrueAndAccountStatus(
                            UserRole.SUPER_ADMIN,
                            UserAccountStatus.ACTIVE)
                    .stream()
                    .findFirst()
                    .orElse(null);
        }

        if (superAdmin == null) {
            return getOrCreateLegacyWorkspace();
        }

        if (superAdmin.getWorkspace() != null) {
            return superAdmin.getWorkspace();
        }

        return ensureDefaultWorkspaceForUser(superAdmin);
    }

    private boolean isActiveSuperAdmin(User user) {
        return user != null
                && user.getRole() == UserRole.SUPER_ADMIN
                && user.getAccountStatus() == UserAccountStatus.ACTIVE
                && Boolean.TRUE.equals(user.getActive());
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

    /**
     * One-time compatible assignment for data/accounts that existed before
     * workspace isolation:
     * - existing non-PLAYER manager accounts stay in the shared CMR workspace;
     * - a PLAYER account with a linked Player follows that Player's workspace;
     * - an unlinked PLAYER account receives a private workspace, even if an
     *   earlier rollout accidentally placed it in the shared CMR workspace.
     *
     * The linked Player record is authoritative for invited accounts.
     */
    @Transactional
    public void backfillExistingUsersIntoLegacyWorkspace() {
        Workspace legacyWorkspace = getOrCreateLegacyWorkspace();
        List<User> existingUsers = userRepository.findAll();

        // First establish the workspaces of accounts that are not linked to
        // an existing player profile. This ensures player creators have a
        // workspace before invited accounts are resolved in the next pass.
        for (User user : existingUsers) {
            if (Boolean.TRUE.equals(user.getDemoAccount())) {
                user.setWorkspace(getPublicDemoWorkspace());
                continue;
            }
            if (playerRepository.findByUser(user).isPresent()) {
                continue;
            }

            if (user.getRole() == UserRole.PLAYER) {
                // Independent players must never inherit the shared legacy
                // workspace merely because their user row predates this fix.
                createPersonalWorkspace(user);
            } else if (user.getWorkspace() == null) {
                user.setWorkspace(legacyWorkspace);
            }
        }

        // Invited users stay with the workspace of their intended Player
        // record, rather than being assigned according to their role or email.
        for (User user : existingUsers) {
            if (Boolean.TRUE.equals(user.getDemoAccount())) {
                user.setWorkspace(getPublicDemoWorkspace());
                continue;
            }
            Player linkedPlayer = playerRepository.findByUser(user).orElse(null);
            if (linkedPlayer == null) {
                continue;
            }

            Workspace targetWorkspace = linkedPlayer.getWorkspace();
            if (targetWorkspace == null && linkedPlayer.getCreatedBy() != null) {
                targetWorkspace = linkedPlayer.getCreatedBy().getWorkspace();
            }
            if (targetWorkspace == null) {
                targetWorkspace = legacyWorkspace;
            }
            user.setWorkspace(targetWorkspace);
        }

        userRepository.saveAll(existingUsers);
        userRepository.flush();

        // Older records were not always stamped with a workspace or creator.
        // Limit this repair to records that predate the legacy workspace's
        // creation so records from later independent accounts are not swept
        // back into the shared CMR workspace on every application restart.
        Instant cutoff = legacyWorkspace.getCreatedAt() == null
                ? Instant.now()
                : legacyWorkspace.getCreatedAt();
        Timestamp legacyCutoff = Timestamp.from(cutoff);

        User legacyOwner = existingUsers.stream()
                .filter(user -> !Boolean.TRUE.equals(user.getDemoAccount())
                        && user.getRole() == UserRole.SUPER_ADMIN)
                .findFirst()
                .orElseGet(() -> existingUsers.stream()
                        .filter(user -> !Boolean.TRUE.equals(user.getDemoAccount())
                                && user.getRole() == UserRole.ADMIN)
                        .findFirst()
                        .orElseGet(() -> existingUsers.stream()
                                .filter(user -> !Boolean.TRUE.equals(user.getDemoAccount()))
                                .findFirst()
                                .orElse(null)));

        if (legacyOwner != null) {
            String[] legacyTables = {"teams", "players", "series", "matches"};
            for (String table : legacyTables) {
                jdbcTemplate.update(
                        "UPDATE " + table + " SET created_by_user_id = ? "
                                + "WHERE created_by_user_id IS NULL AND created_at < ?",
                        legacyOwner.getId(),
                        legacyCutoff);

                // Snapshot the creator's current workspace only for records
                // that existed before the legacy migration cutoff.
                jdbcTemplate.update(
                        "UPDATE " + table
                                + " SET workspace_id = ("
                                + "SELECT users.workspace_id FROM users "
                                + "WHERE users.id = " + table + ".created_by_user_id) "
                                + "WHERE created_by_user_id IS NOT NULL "
                                + "AND workspace_id IS NULL AND created_at < ?",
                        legacyCutoff);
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

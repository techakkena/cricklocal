package com.cricklocal.service;

import com.cricklocal.dto.PermissionItemResponse;
import com.cricklocal.dto.RoleDefaultPermissionsResponse;
import com.cricklocal.dto.UserPermissionResponse;
import com.cricklocal.entity.PermissionAction;
import com.cricklocal.entity.PermissionModule;
import com.cricklocal.entity.RolePermission;
import com.cricklocal.entity.User;
import com.cricklocal.entity.UserAccountStatus;
import com.cricklocal.entity.UserPermissionOverride;
import com.cricklocal.entity.UserRole;
import com.cricklocal.repository.PermissionModuleRepository;
import com.cricklocal.repository.RolePermissionRepository;
import com.cricklocal.repository.UserPermissionOverrideRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@Transactional(readOnly = true)
public class PermissionService {

    private final PermissionModuleRepository permissionModuleRepository;
    private final RolePermissionRepository rolePermissionRepository;
    private final UserPermissionOverrideRepository userPermissionOverrideRepository;
    private final AdminAccessService adminAccessService;

    public PermissionService(
            PermissionModuleRepository permissionModuleRepository,
            RolePermissionRepository rolePermissionRepository,
            UserPermissionOverrideRepository userPermissionOverrideRepository,
            AdminAccessService adminAccessService) {

        this.permissionModuleRepository = permissionModuleRepository;
        this.rolePermissionRepository = rolePermissionRepository;
        this.userPermissionOverrideRepository =
                userPermissionOverrideRepository;
        this.adminAccessService = adminAccessService;
    }

    /**
     * Check whether a user has a specific permission.
     *
     * Effective permission:
     *
     * SUPER_ADMIN
     *      -> always allowed
     *
     * ADMIN / PLAYER
     *      -> user override if present
     *      -> otherwise role default
     */
    public boolean hasPermission(
            User user,
            String moduleKey,
            PermissionAction action) {

        if (user == null) {
            return false;
        }

        if (user.getAccountStatus() != UserAccountStatus.ACTIVE) {
            return false;
        }

        if (!Boolean.TRUE.equals(user.getActive())) {
            return false;
        }

        if (moduleKey == null || moduleKey.isBlank()) {
            return false;
        }

        if (action == null) {
            return false;
        }

        /*
         * SUPER_ADMIN bypasses normal permission configuration.
         */
        if (user.getRole() == UserRole.SUPER_ADMIN) {
            return true;
        }

        // During a PLAYER's active standard trial, evaluate permissions
        // against ADMIN defaults without changing the persisted user role.
        UserRole permissionRole = resolvePermissionRole(user);

        // An expired Admin trial is read-only. It cannot fall back to the
        // standard trial even when the original account is less than 30 days old.
        if (user.getRole() == UserRole.ADMIN
                && action != PermissionAction.VIEW
                && !adminAccessService.hasActiveAdminAccess(user)) {
            return false;
        }

        if (!RolePermissionPolicy.isAllowed(permissionRole, moduleKey, action)) {
            return false;
        }

        PermissionModule module =
                permissionModuleRepository
                        .findByModuleKey(moduleKey)
                        .orElse(null);

        if (module == null
                || !Boolean.TRUE.equals(module.getActive())) {

            return false;
        }

        /*
         * First check user-specific override.
         */
        UserPermissionOverride override =
                userPermissionOverrideRepository
                        .findByUser_IdAndModule_ModuleKeyAndAction(
                                user.getId(),
                                moduleKey,
                                action
                        )
                        .orElse(null);

        if (override != null
                && override.getAllowed() != null) {

            return Boolean.TRUE.equals(
                    override.getAllowed()
            );
        }

        /*
         * No override -> use role default.
         */
        RolePermission rolePermission =
                rolePermissionRepository
                        .findByRoleAndModule_ModuleKeyAndAction(
                                permissionRole,
                                moduleKey,
                                action
                        )
                        .orElse(null);

        return rolePermission != null
                && Boolean.TRUE.equals(
                        rolePermission.getAllowed()
                );
    }

    /**
     * Return all active permission modules.
     *
     * Used by Super Admin permission management APIs.
     */
    public List<PermissionModule> getActiveModules() {

        return permissionModuleRepository
                .findByActiveTrueOrderByIdAsc();
    }

    /**
     * Get the complete effective permission matrix for one user.
     *
     * For every active module and every action:
     *
     * roleDefault = permission configured for user's role
     *
     * override = user-specific override
     *
     * effective =
     *      override if explicitly configured
     *      otherwise roleDefault
     */
    public UserPermissionResponse getUserPermissions(
            User user) {

        if (user == null) {
            throw new IllegalArgumentException(
                    "User cannot be null"
            );
        }

        if (user.getRole() == UserRole.SUPER_ADMIN) {
            throw new IllegalArgumentException(
                    "Super Admin permissions cannot be modified"
            );
        }

        /*
         * Load active modules once.
         */
        List<PermissionModule> modules =
                permissionModuleRepository
                        .findByActiveTrueOrderByIdAsc();

        /*
         * Load all role permissions once.
         * This avoids querying the database for every
         * module/action combination.
         */
        UserRole permissionRole = resolvePermissionRole(user);
        List<RolePermission> rolePermissions =
                rolePermissionRepository
                        .findByRole(permissionRole);

        Map<String, Boolean> roleDefaults =
                new HashMap<>();

        for (RolePermission rolePermission
                : rolePermissions) {

            String key =
                    buildPermissionKey(
                            rolePermission.getModule()
                                    .getModuleKey(),
                            rolePermission.getAction()
                    );

            roleDefaults.put(
                    key,
                    rolePermission.getAllowed()
            );
        }

        /*
         * Load all user overrides once.
         */
        List<UserPermissionOverride> overrides =
                userPermissionOverrideRepository
                        .findByUser_Id(user.getId());

        Map<String, Boolean> userOverrides =
                new HashMap<>();

        for (UserPermissionOverride override
                : overrides) {

            /*
             * A null override means role default.
             * Normally reset deletes the override row,
             * but we still safely ignore null values.
             */
            if (override.getAllowed() == null) {
                continue;
            }

            String key =
                    buildPermissionKey(
                            override.getModule()
                                    .getModuleKey(),
                            override.getAction()
                    );

            userOverrides.put(
                    key,
                    override.getAllowed()
            );
        }

        boolean adminWriteAccessActive =
                user.getRole() != UserRole.ADMIN
                        || adminAccessService.hasActiveAdminAccess(user);

        /*
         * Build complete permission matrix.
         */
        List<PermissionItemResponse> permissions =
                modules.stream()
                        .flatMap(module ->
                                java.util.Arrays
                                        .stream(
                                                PermissionAction
                                                        .values()
                                        )
                                        .map(action -> {

                                            String key =
                                                    buildPermissionKey(
                                                            module.getModuleKey(),
                                                            action
                                                    );

                                            Boolean roleDefault =
                                                    roleDefaults.get(key);

                                            Boolean override =
                                                    userOverrides.get(key);

                                            boolean playerPolicyAllowed =
                                                    isRolePolicyAllowed(permissionRole, module.getModuleKey(), action);

                                            Boolean effective =
                                                    playerPolicyAllowed
                                                            && (action == PermissionAction.VIEW || adminWriteAccessActive)
                                                            && (override != null
                                                            ? override
                                                            : Boolean.TRUE.equals(roleDefault));

                                            return new PermissionItemResponse(
                                                    module.getModuleKey(),
                                                    module.getModuleName(),
                                                    action,
                                                    roleDefault,
                                                    override,
                                                    effective
                                            );
                                        })
                        )
                        .toList();

        return new UserPermissionResponse(
                user.getId(),
                user.getEmail(),
                user.getDisplayName(),
                user.getRole(),
                permissions
        );
    }


    /**
    * Returns the effective permission matrix for the currently
    * authenticated user, including SUPER_ADMIN.
    */
    public UserPermissionResponse getEffectivePermissions(User user) {

        if (user == null) {
                throw new IllegalArgumentException("User cannot be null");
        }

        if (user.getAccountStatus() != UserAccountStatus.ACTIVE
                || !Boolean.TRUE.equals(user.getActive())) {
                throw new IllegalStateException("User account is inactive");
        }

        boolean isSuperAdmin = user.getRole() == UserRole.SUPER_ADMIN;
        UserRole permissionRole = isSuperAdmin
                ? UserRole.SUPER_ADMIN
                : resolvePermissionRole(user);
        boolean adminWriteAccessActive = isSuperAdmin
                || user.getRole() != UserRole.ADMIN
                || adminAccessService.hasActiveAdminAccess(user);

        List<PermissionModule> modules =
                permissionModuleRepository.findByActiveTrueOrderByIdAsc();

        Map<String, Boolean> roleDefaults = new HashMap<>();
        Map<String, Boolean> userOverrides = new HashMap<>();

        if (!isSuperAdmin) {

                List<RolePermission> rolePermissions =
                        rolePermissionRepository.findByRole(permissionRole);

                for (RolePermission permission : rolePermissions) {
                String key = buildPermissionKey(
                        permission.getModule().getModuleKey(),
                        permission.getAction()
                );

                roleDefaults.put(key, permission.getAllowed());
                }

                List<UserPermissionOverride> overrides =
                        userPermissionOverrideRepository.findByUser_Id(user.getId());

                for (UserPermissionOverride override : overrides) {

                if (override.getAllowed() == null) {
                        continue;
                }

                String key = buildPermissionKey(
                        override.getModule().getModuleKey(),
                        override.getAction()
                );

                userOverrides.put(key, override.getAllowed());
                }
        }

        List<PermissionItemResponse> permissions =
                modules.stream()
                        .flatMap(module ->
                                java.util.Arrays.stream(PermissionAction.values())
                                        .map(action -> {

                                                String key = buildPermissionKey(
                                                        module.getModuleKey(),
                                                        action
                                                );

                                                Boolean roleDefault = isSuperAdmin
                                                        ? Boolean.TRUE
                                                        : roleDefaults.get(key);

                                                Boolean override = isSuperAdmin
                                                        ? null
                                                        : userOverrides.get(key);

                                                boolean playerPolicyAllowed =
                                                        isRolePolicyAllowed(permissionRole, module.getModuleKey(), action);

                                                boolean effective = isSuperAdmin
                                                        || (playerPolicyAllowed
                                                        && (action == PermissionAction.VIEW || adminWriteAccessActive)
                                                        && (override != null
                                                        ? override
                                                        : Boolean.TRUE.equals(roleDefault)));

                                                return new PermissionItemResponse(
                                                        module.getModuleKey(),
                                                        module.getModuleName(),
                                                        action,
                                                        roleDefault,
                                                        override,
                                                        effective
                                                );
                                        })
                        )
                        .toList();

        return new UserPermissionResponse(
                user.getId(),
                user.getEmail(),
                user.getDisplayName(),
                user.getRole(),
                permissions
        );
    }
    /**
     * Create, update, or reset one user permission.
     *
     * allowed = true
     *      -> explicitly allow
     *
     * allowed = false
     *      -> explicitly deny
     *
     * allowed = null
     *      -> reset to role default
     */
    @Transactional
    public void updateUserPermission(
            User user,
            String moduleKey,
            PermissionAction action,
            Boolean allowed) {

        if (user == null) {
            throw new IllegalArgumentException(
                    "User cannot be null"
            );
        }

        if (user.getRole() == UserRole.SUPER_ADMIN) {
            throw new IllegalArgumentException(
                    "Super Admin permissions cannot be modified"
            );
        }

        if (moduleKey == null || moduleKey.isBlank()) {
            throw new IllegalArgumentException(
                    "Module key is required"
            );
        }

        if (action == null) {
            throw new IllegalArgumentException(
                    "Permission action is required"
            );
        }

        // Active standard-trial PLAYER accounts use the ADMIN policy.
        // Once the trial expires, the PLAYER policy denies all write actions,
        // including any old override that may still exist.
        UserRole permissionRole = resolvePermissionRole(user);
        if ((user.getRole() == UserRole.PLAYER || user.getRole() == UserRole.VIEWER)
                && allowed != null
                && !isRolePolicyAllowed(permissionRole, moduleKey, action)) {
            throw new IllegalArgumentException(
                    "PLAYER overrides are limited to VIEW access for team-scoped cricket modules");
        }

        PermissionModule module =
                permissionModuleRepository
                        .findByModuleKey(moduleKey)
                        .orElseThrow(() ->
                                new IllegalArgumentException(
                                        "Permission module not found: "
                                                + moduleKey
                                )
                        );

        if (!Boolean.TRUE.equals(module.getActive())) {
            throw new IllegalArgumentException(
                    "Permission module is inactive: "
                            + moduleKey
            );
        }

        UserPermissionOverride override =
                userPermissionOverrideRepository
                        .findByUser_IdAndModule_ModuleKeyAndAction(
                                user.getId(),
                                moduleKey,
                                action
                        )
                        .orElse(null);

        /*
         * null means reset this permission
         * back to role default.
         */
        if (allowed == null) {

            if (override != null) {
                userPermissionOverrideRepository.delete(
                        override
                );
            }

            return;
        }

        /*
         * Create a new override if one doesn't exist.
         */
        if (override == null) {

            override =
                    new UserPermissionOverride();

            override.setUser(user);
            override.setModule(module);
            override.setAction(action);
        }

        /*
         * Explicitly allow or deny.
         */
        override.setAllowed(allowed);

        userPermissionOverrideRepository.save(
                override
        );
    }

    /**
     * Reset ALL permission overrides for a user.
     *
     * After reset, the user will receive only the
     * default permissions defined for their role.
     */
    @Transactional
    public void resetUserPermissions(
            User user) {

        if (user == null) {
            throw new IllegalArgumentException(
                    "User cannot be null"
            );
        }

        if (user.getRole() == UserRole.SUPER_ADMIN) {
            throw new IllegalArgumentException(
                    "Super Admin permissions cannot be reset"
            );
        }

        userPermissionOverrideRepository
                .deleteByUser_Id(user.getId());
    }

    /**
     * Return the configurable default permission matrix for ADMIN or PLAYER.
     */
    public RoleDefaultPermissionsResponse getRoleDefaultPermissions(
            UserRole role) {

        validateConfigurableRole(role);

        List<PermissionModule> modules =
                permissionModuleRepository.findByActiveTrueOrderByIdAsc();

        Map<String, Boolean> defaults = new HashMap<>();

        for (RolePermission permission : rolePermissionRepository.findByRole(role)) {
            String key = buildPermissionKey(
                    permission.getModule().getModuleKey(),
                    permission.getAction()
            );
            defaults.put(key, Boolean.TRUE.equals(permission.getAllowed()));
        }

        List<PermissionItemResponse> permissions =
                modules.stream()
                        .flatMap(module ->
                                java.util.Arrays.stream(PermissionAction.values())
                                        .map(action -> {
                                            String key = buildPermissionKey(
                                                    module.getModuleKey(),
                                                    action
                                            );
                                            boolean allowed = Boolean.TRUE.equals(
                                                    defaults.get(key)
                                            );

                                            return new PermissionItemResponse(
                                                    module.getModuleKey(),
                                                    module.getModuleName(),
                                                    action,
                                                    allowed,
                                                    null,
                                                    allowed
                                            );
                                        })
                        )
                        .toList();

        return new RoleDefaultPermissionsResponse(role, permissions);
    }

    /**
     * Change one role default. Users with no individual override inherit
     * this value immediately; explicit user overrides remain untouched.
     */
    @Transactional
    public RoleDefaultPermissionsResponse updateRoleDefaultPermission(
            UserRole role,
            String moduleKey,
            PermissionAction action,
            Boolean allowed) {

        validateConfigurableRole(role);

        if (moduleKey == null || moduleKey.isBlank()) {
            throw new IllegalArgumentException("Module key is required");
        }
        if (action == null) {
            throw new IllegalArgumentException("Permission action is required");
        }
        if (allowed == null) {
            throw new IllegalArgumentException("Allowed value is required");
        }

        if ((role == UserRole.PLAYER || role == UserRole.VIEWER)
                && !isRolePolicyAllowed(role, moduleKey, action)) {
            throw new IllegalArgumentException(
                    "PLAYER defaults are limited to VIEW access for team-scoped cricket modules");
        }

        PermissionModule module = permissionModuleRepository
                .findByModuleKey(moduleKey)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Permission module not found: " + moduleKey
                        )
                );

        if (!Boolean.TRUE.equals(module.getActive())) {
            throw new IllegalArgumentException(
                    "Permission module is inactive: " + moduleKey
            );
        }

        RolePermission rolePermission = rolePermissionRepository
                .findByRoleAndModule_ModuleKeyAndAction(role, moduleKey, action)
                .orElseGet(() -> {
                    RolePermission created = new RolePermission();
                    created.setRole(role);
                    created.setModule(module);
                    created.setAction(action);
                    return created;
                });

        rolePermission.setAllowed(allowed);
        rolePermissionRepository.save(rolePermission);

        return getRoleDefaultPermissions(role);
    }

    private void validateConfigurableRole(UserRole role) {
        if (role != UserRole.ADMIN && role != UserRole.PLAYER
                && role != UserRole.VIEWER) {
            throw new IllegalArgumentException(
                    "Only ADMIN, PLAYER and VIEWER role defaults can be configured"
            );
        }
    }

    private UserRole resolvePermissionRole(User user) {
        if (user.getRole() == UserRole.PLAYER
                && adminAccessService.hasActiveStandardTrial(user)) {
            return UserRole.ADMIN;
        }
        return user.getRole();
    }

    private boolean isRolePolicyAllowed(
            UserRole role,
            String moduleKey,
            PermissionAction action) {
        return RolePermissionPolicy.isAllowed(role, moduleKey, action);
    }

    /**
     * Internal permission key.
     *
     * Example:
     * TEAMS:VIEW
     * TEAMS:CREATE
     * MATCHES:EDIT
     */
    private String buildPermissionKey(
            String moduleKey,
            PermissionAction action) {

        return moduleKey + ":" + action.name();
    }
}
import { useEffect, useMemo, useState } from "react";
import type {
  PermissionAction,
  PermissionItemResponse,
  RoleDefaultPermissionsResponse,
  RoleDefaultPermissionRequest,
  UserRole,
} from "../../api/types";
import {
  getRoleDefaultPermissions,
  updateRoleDefaultPermission,
} from "../../api/permissionsApi";

type ConfigurableRole = Extract<UserRole, "ADMIN" | "PLAYER" | "VIEWER">;
type PendingChanges = Record<string, boolean>;

const ACTIONS: PermissionAction[] = [
  "VIEW",
  "CREATE",
  "EDIT",
  "DELETE",
  "APPROVE",
];

const PLAYER_ALLOWED_DEFAULT_MODULES = [
  "DASHBOARD",
  "TEAMS",
  "PLAYERS",
  "SERIES",
  "MATCHES",
  "MATCH_PREPARATION",
  "MATCH_CENTER",
  "LIVE_SCORING",
  "SCORECARDS",
  "STATISTICS",
  "LEADERBOARDS",
  "HISTORY",
];

const VIEWER_ALLOWED_DEFAULT_MODULES = [
  "DASHBOARD",
  "PLAYERS",
  "MATCHES",
  "MATCH_PREPARATION",
  "MATCH_CENTER",
  "LIVE_SCORING",
  "SCORECARDS",
  "HISTORY",
];

function isConfigurableForRole(
  role: ConfigurableRole,
  permission: PermissionItemResponse,
): boolean {
  if (role === "ADMIN") return true;
  const allowedModules = role === "PLAYER"
    ? PLAYER_ALLOWED_DEFAULT_MODULES
    : VIEWER_ALLOWED_DEFAULT_MODULES;
  return permission.action === "VIEW" && allowedModules.includes(permission.moduleKey);
}

const MODULE_GROUPS: Record<string, string[]> = {
  General: ["DASHBOARD", "SETTINGS"],
  "Players & Teams": [
    "TEAMS",
    "PLAYERS",
    "GLOBAL_PLAYERS",
    "LOCAL_PLAYERS",
    "PLAYER_REGISTRATIONS",
  ],
  Competition: ["SERIES", "MATCHES", "MATCH_PREPARATION"],
  Scoring: ["MATCH_CENTER", "LIVE_SCORING", "SCORECARDS"],
  Analytics: ["STATISTICS", "LEADERBOARDS", "HISTORY"],
};

function permissionKey(permission: PermissionItemResponse): string {
  return permission.moduleKey + ":" + permission.action;
}

interface RoleDefaultPermissionsPanelProps {
  onSaved?: () => void | Promise<void>;
}

export default function RoleDefaultPermissionsPanel({
  onSaved,
}: RoleDefaultPermissionsPanelProps) {
  const [selectedRole, setSelectedRole] =
    useState<ConfigurableRole>("ADMIN");
  const [roleDefaults, setRoleDefaults] =
    useState<RoleDefaultPermissionsResponse | null>(null);
  const [pendingChanges, setPendingChanges] =
    useState<PendingChanges>({});
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [message, setMessage] = useState("");
  const [error, setError] = useState("");

  useEffect(() => {
    let cancelled = false;

    async function loadDefaults() {
      try {
        setLoading(true);
        setError("");
        setMessage("");
        setPendingChanges({});

        const response = await getRoleDefaultPermissions(selectedRole);
        if (!cancelled) {
          setRoleDefaults(response);
        }
      } catch (err) {
        console.error(err);
        if (!cancelled) {
          setError("Failed to load " + selectedRole + " default permissions.");
          setRoleDefaults(null);
        }
      } finally {
        if (!cancelled) setLoading(false);
      }
    }

    void loadDefaults();
    return () => {
      cancelled = true;
    };
  }, [selectedRole]);

  const hasChanges = Object.keys(pendingChanges).length > 0;

  const groupedModules = useMemo(() => {
    if (!roleDefaults) return [];

    const modules = Array.from(
      new Map(
        roleDefaults.permissions.map((permission) => [
          permission.moduleKey,
          permission,
        ]),
      ).values(),
    );

    const groups: {
      group: string;
      modules: PermissionItemResponse[];
    }[] = [];

    Object.entries(MODULE_GROUPS).forEach(([group, moduleKeys]) => {
      const groupModules = moduleKeys
        .map((key) =>
          modules.find((module) => module.moduleKey === key),
        )
        .filter(Boolean) as PermissionItemResponse[];

      if (groupModules.length > 0) {
        groups.push({ group, modules: groupModules });
      }
    });

    const groupedKeys = Object.values(MODULE_GROUPS).flat();
    const remaining = modules.filter(
      (module) => !groupedKeys.includes(module.moduleKey),
    );

    if (remaining.length > 0) {
      groups.push({ group: "Other", modules: remaining });
    }

    return groups;
  }, [roleDefaults]);

  const configurablePermissions =
    roleDefaults?.permissions.filter((permission) =>
      isConfigurableForRole(selectedRole, permission),
    ) ?? [];

  const allowedCount = configurablePermissions.filter((permission) => {
    const key = permissionKey(permission);
    return Object.prototype.hasOwnProperty.call(pendingChanges, key)
      ? pendingChanges[key]
      : permission.roleDefault === true;
  }).length;

  const totalCount = configurablePermissions.length;

  function getDisplayedValue(permission: PermissionItemResponse): boolean {
    const key = permissionKey(permission);
    return Object.prototype.hasOwnProperty.call(pendingChanges, key)
      ? pendingChanges[key]
      : permission.roleDefault === true;
  }

  function togglePermission(permission: PermissionItemResponse) {
    const key = permissionKey(permission);
    setPendingChanges((current) => {
      const currentValue = Object.prototype.hasOwnProperty.call(current, key)
        ? current[key]
        : permission.roleDefault === true;
      const nextValue = !currentValue;
      const originalValue = permission.roleDefault === true;

      if (nextValue === originalValue) {
        const next = { ...current };
        delete next[key];
        return next;
      }

      return {
        ...current,
        [key]: nextValue,
      };
    });
    setMessage("");
    setError("");
  }

  function discardChanges() {
    setPendingChanges({});
    setMessage("");
    setError("");
  }

  async function saveChanges() {
    if (!roleDefaults || !hasChanges) return;

    try {
      setSaving(true);
      setMessage("");
      setError("");

      let updated = roleDefaults;

      for (const permission of roleDefaults.permissions) {
        const key = permissionKey(permission);
        if (!Object.prototype.hasOwnProperty.call(pendingChanges, key)) {
          continue;
        }

        const request: RoleDefaultPermissionRequest = {
          moduleKey: permission.moduleKey,
          action: permission.action,
          allowed: pendingChanges[key],
        };

        updated = await updateRoleDefaultPermission(selectedRole, request);
      }

      setRoleDefaults(updated);
      setPendingChanges({});
      setMessage(
        selectedRole +
          " default permissions saved. Users without individual overrides will inherit these settings.",
      );
      try {
        await onSaved?.();
      } catch (refreshError) {
        console.error("Role defaults saved, but user list refresh failed.", refreshError);
      }
    } catch (err) {
      console.error(err);
      setError("Failed to save role defaults. Please reload and check the saved values.");
    } finally {
      setSaving(false);
    }
  }

  function selectRole(role: ConfigurableRole) {
    if (role === selectedRole) return;

    if (
      hasChanges &&
      !window.confirm("Discard unsaved " + selectedRole + " default changes?")
    ) {
      return;
    }

    setPendingChanges({});
    setSelectedRole(role);
  }

  return (
    <div className="space-y-6">
      <div className="rounded-xl border border-gray-200 bg-white p-5 dark:border-gray-800 dark:bg-white/[0.03]">
        <div className="flex flex-col gap-4 lg:flex-row lg:items-center lg:justify-between">
          <div>
            <h2 className="text-lg font-semibold text-gray-900 dark:text-white">
              Role Default Permissions
            </h2>
            <p className="mt-1 max-w-3xl text-sm text-gray-500 dark:text-gray-400">
              Configure standard permissions for ADMIN, PLAYER and VIEWER accounts.
              Individual user overrides are not changed by these settings.
            </p>
          </div>

          <div className="flex shrink-0 gap-2">
            {(["ADMIN", "PLAYER", "VIEWER"] as const).map((role) => (
              <button
                key={role}
                type="button"
                onClick={() => selectRole(role)}
                disabled={loading || saving}
                className={
                  "rounded-lg px-5 py-2.5 text-sm font-semibold transition disabled:opacity-50 " +
                  (selectedRole === role
                    ? "bg-brand-500 text-white"
                    : "border border-gray-300 bg-white text-gray-700 hover:bg-gray-50 dark:border-gray-700 dark:bg-gray-900 dark:text-gray-300 dark:hover:bg-white/[0.04]")
                }
              >
                {role}
              </button>
            ))}
          </div>
        </div>

        <div className="mt-5 grid grid-cols-2 gap-3 sm:max-w-md">
          <div className="rounded-lg border border-green-200 bg-green-50 p-3 dark:border-green-900/30 dark:bg-green-900/10">
            <div className="text-xs font-medium text-green-700 dark:text-green-400">
              Allowed defaults
            </div>
            <div className="mt-1 text-2xl font-semibold text-green-800 dark:text-green-300">
              {allowedCount}
            </div>
          </div>
          <div className="rounded-lg border border-gray-200 bg-gray-50 p-3 dark:border-gray-800 dark:bg-gray-900/30">
            <div className="text-xs font-medium text-gray-500 dark:text-gray-400">
              Total permissions
            </div>
            <div className="mt-1 text-2xl font-semibold text-gray-900 dark:text-white">
              {totalCount}
            </div>
          </div>
        </div>
      </div>

      {message && (
        <div className="rounded-lg border border-green-200 bg-green-50 px-4 py-3 text-sm text-green-700 dark:border-green-900/40 dark:bg-green-900/10 dark:text-green-400">
          {message}
        </div>
      )}
      {error && (
        <div className="rounded-lg border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-700 dark:border-red-900/40 dark:bg-red-900/10 dark:text-red-400">
          {error}
        </div>
      )}

      {loading ? (
        <div className="rounded-xl border border-gray-200 bg-white p-10 text-center text-sm text-gray-500 dark:border-gray-800 dark:bg-white/[0.03] dark:text-gray-400">
          Loading role defaults...
        </div>
      ) : !roleDefaults ? (
        <div className="rounded-xl border border-gray-200 bg-white p-10 text-center text-sm text-gray-500 dark:border-gray-800 dark:bg-white/[0.03] dark:text-gray-400">
          Role defaults are unavailable.
        </div>
      ) : (
        <>
          <div className="rounded-xl border border-blue-200 bg-blue-50 px-4 py-3 text-sm text-blue-800 dark:border-blue-900/40 dark:bg-blue-900/10 dark:text-blue-300">
            Changes to {selectedRole} defaults apply to users of this role who
            inherit their permissions. A user's explicit permission override
            continues to take precedence.
          </div>

          {groupedModules.map((group) => (
            <div
              key={group.group}
              className="overflow-hidden rounded-xl border border-gray-200 bg-white dark:border-gray-800 dark:bg-white/[0.03]"
            >
              <div className="border-b border-gray-200 px-5 py-4 dark:border-gray-800">
                <h3 className="text-sm font-semibold text-gray-900 dark:text-white">
                  {group.group}
                </h3>
                <p className="mt-1 text-xs text-gray-500 dark:text-gray-400">
                  Set the default module actions for {selectedRole} users.
                </p>
              </div>

              <div className="overflow-x-auto">
                <table className="min-w-[850px] w-full">
                  <thead>
                    <tr className="border-b border-gray-200 bg-gray-50/70 dark:border-gray-800 dark:bg-white/[0.02]">
                      <th className="px-5 py-3 text-left text-xs font-semibold uppercase tracking-wide text-gray-500 dark:text-gray-400">
                        Module
                      </th>
                      {ACTIONS.map((action) => (
                        <th
                          key={action}
                          className="px-3 py-3 text-center text-xs font-semibold uppercase tracking-wide text-gray-500 dark:text-gray-400"
                        >
                          {action}
                        </th>
                      ))}
                    </tr>
                  </thead>
                  <tbody>
                    {group.modules.map((module) => (
                      <tr
                        key={module.moduleKey}
                        className="border-b border-gray-100 last:border-b-0 dark:border-gray-800"
                      >
                        <td className="px-5 py-4">
                          <div className="text-sm font-semibold text-gray-900 dark:text-white">
                            {module.moduleName}
                          </div>
                          <div className="mt-0.5 text-[11px] text-gray-400">
                            {module.moduleKey}
                          </div>
                        </td>

                        {ACTIONS.map((action) => {
                          const permission = roleDefaults.permissions.find(
                            (item) =>
                              item.moduleKey === module.moduleKey &&
                              item.action === action,
                          );

                          if (!permission) {
                            return (
                              <td
                                key={action}
                                className="px-3 py-4 text-center text-gray-300 dark:text-gray-600"
                              >
                                —
                              </td>
                            );
                          }

                          const key = permissionKey(permission);
                          const pending = Object.prototype.hasOwnProperty.call(
                            pendingChanges,
                            key,
                          );
                          const allowed = getDisplayedValue(permission);
                          const restrictedByPlayerPolicy =
                            !isConfigurableForRole(selectedRole, permission);

                          return (
                            <td
                              key={action}
                              className="px-3 py-4 text-center"
                            >
                              <div className="flex flex-col items-center gap-1.5">
                                {restrictedByPlayerPolicy ? (
                                  <span
                                    className="inline-flex min-w-[88px] justify-center rounded-full bg-gray-100 px-3 py-1.5 text-[11px] font-semibold text-gray-500 dark:bg-gray-800 dark:text-gray-400"
                                    title="PLAYER and VIEWER are read-only roles with restricted module access."
                                  >
                                    Restricted
                                  </span>
                                ) : (
                                  <button
                                  type="button"
                                  onClick={() => togglePermission(permission)}
                                  disabled={saving}
                                  className={
                                    "min-w-[88px] rounded-full px-3 py-1.5 text-[11px] font-semibold transition disabled:opacity-50 " +
                                    (allowed
                                      ? "bg-green-100 text-green-700 hover:bg-green-200 dark:bg-green-900/30 dark:text-green-400 dark:hover:bg-green-900/50"
                                      : "bg-red-100 text-red-700 hover:bg-red-200 dark:bg-red-900/30 dark:text-red-400 dark:hover:bg-red-900/50")
                                  }
                                >
                                  {allowed ? "Allowed" : "Denied"}
                                  </button>
                                )}
                                <span className="text-[10px] text-gray-400">
                                  {restrictedByPlayerPolicy
                                    ? "Platform policy"
                                    : pending
                                      ? "Unsaved"
                                      : "Default"}
                                </span>
                              </div>
                            </td>
                          );
                        })}
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            </div>
          ))}

          <div className="sticky bottom-4 z-10 flex flex-col gap-3 rounded-xl border border-brand-200 bg-white/95 p-4 shadow-lg backdrop-blur dark:border-brand-900/40 dark:bg-gray-900/95 sm:flex-row sm:items-center sm:justify-between">
            <div>
              <div className="text-sm font-semibold text-gray-900 dark:text-white">
                {hasChanges ? "Unsaved role default changes" : "Role defaults"}
              </div>
              <div className="mt-1 text-xs text-gray-500 dark:text-gray-400">
                {hasChanges
                  ? Object.keys(pendingChanges).length + " permission(s) changed."
                  : "Select permissions to change, then choose Save Changes."}
              </div>
            </div>
            <div className="flex gap-3">
              <button
                type="button"
                onClick={discardChanges}
                disabled={!hasChanges || saving}
                className="rounded-lg border border-gray-300 px-4 py-2.5 text-sm font-medium text-gray-700 hover:bg-gray-50 disabled:opacity-40 dark:border-gray-700 dark:text-gray-300 dark:hover:bg-white/[0.04]"
              >
                Discard
              </button>
              <button
                type="button"
                onClick={saveChanges}
                disabled={!hasChanges || saving}
                className="rounded-lg bg-brand-500 px-5 py-2.5 text-sm font-medium text-white hover:bg-brand-600 disabled:opacity-40"
              >
                {saving ? "Saving..." : "Save Changes"}
              </button>
            </div>
          </div>
        </>
      )}
    </div>
  );
}

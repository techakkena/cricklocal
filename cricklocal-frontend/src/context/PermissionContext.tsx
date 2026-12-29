import {
  createContext,
  useCallback,
  useContext,
  useEffect,
  useState,
} from "react";
import type { ReactNode } from "react";

import { useAuth } from "./AuthContext";
import { getCurrentUserPermissions } from "../api/permissionsApi";

import type {
  PermissionAction,
  PermissionItemResponse,
} from "../api/types";

interface PermissionContextType {
  permissions: PermissionItemResponse[];
  loading: boolean;
  hasPermission: (
    moduleKey: string,
    action: PermissionAction
  ) => boolean;
  refreshPermissions: () => Promise<void>;
}

const PermissionContext =
  createContext<PermissionContextType | undefined>(undefined);

export function PermissionProvider({
  children,
}: {
  children: ReactNode;
}) {
  const { user, loading: authLoading } = useAuth();

  const [permissions, setPermissions] =
    useState<PermissionItemResponse[]>([]);

  const [loading, setLoading] = useState(true);

  const userId = user?.id ?? null;
  const userActive = user?.active ?? false;

  const refreshPermissions = useCallback(async () => {
    if (authLoading) {
      setLoading(true);
      return;
    }

    if (!userId || !userActive) {
      setPermissions([]);
      setLoading(false);
      return;
    }

    setLoading(true);

    try {
      const response = await getCurrentUserPermissions();
      setPermissions(response.permissions);
    } catch (error) {
      console.error(
        "Failed to load effective permissions:",
        error
      );
      setPermissions([]);
    } finally {
      setLoading(false);
    }
  }, [authLoading, userId, userActive]);

  useEffect(() => {
    void refreshPermissions();
  }, [refreshPermissions]);

  const hasPermission = useCallback(
    (
      moduleKey: string,
      action: PermissionAction
    ): boolean => {

      if (!userActive) {
        return false;
      }

      if (user?.demoAccount && action !== "VIEW") {
        return false;
      }

      if (user?.role === "SUPER_ADMIN") {
        return true;
      }

      if (loading) {
        return false;
      }

      return permissions.some(
        (permission) =>
          permission.moduleKey === moduleKey
          && permission.action === action
          && permission.effective
      );
    },
    [user, userActive, permissions, loading]
  );

  return (
    <PermissionContext.Provider
      value={{
        permissions,
        loading,
        hasPermission,
        refreshPermissions,
      }}
    >
      {children}
    </PermissionContext.Provider>
  );
}

export function usePermissions() {
  const context = useContext(PermissionContext);

  if (!context) {
    throw new Error(
      "usePermissions must be used within PermissionProvider"
    );
  }

  return context;
}

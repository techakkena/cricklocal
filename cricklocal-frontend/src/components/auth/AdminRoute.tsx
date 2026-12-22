import type React from "react";
import { Navigate } from "react-router";
import { useAuth } from "../../context/AuthContext";

interface AdminRouteProps {
  children: React.ReactNode;
}

export default function AdminRoute({
  children,
}: AdminRouteProps) {
  const { user, loading } = useAuth();

  if (loading) {
    return null;
  }

  if (!user) {
    return <Navigate to="/signin" replace />;
  }

  const hasAdminFeatureAccess =
    (user.role === "ADMIN" && user.adminAccess?.active === true) ||
    (user.role === "PLAYER" && user.standardTrial?.active === true);

  if (
    user.role !== "SUPER_ADMIN" &&
    !hasAdminFeatureAccess
  ) {
    return <Navigate to="/" replace />;
  }

  return <>{children}</>;
}
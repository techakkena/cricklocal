import { useAuth } from "../../context/AuthContext";

function formatTrialDate(value: string | null): string {
  if (!value) return "not available";

  return new Intl.DateTimeFormat("en-IN", {
    day: "numeric",
    month: "short",
    year: "numeric",
  }).format(new Date(value));
}

export default function TrialStatusBanner() {
  const { user } = useAuth();

  if (!user || user.role === "SUPER_ADMIN") {
    return null;
  }

  if (user.role === "ADMIN") {
    if (user.adminAccess.active) {
      return (
        <div className="mb-5 rounded-lg border border-blue-200 bg-blue-50 px-4 py-3 text-sm text-blue-800 dark:border-blue-900/50 dark:bg-blue-900/20 dark:text-blue-200">
          <strong>Admin trial active.</strong>{" "}
          {typeof user.adminAccess.daysRemaining === "number" && (
            <>
              {user.adminAccess.daysRemaining} day
              {user.adminAccess.daysRemaining === 1 ? "" : "s"} remaining.{" "}
            </>
          )}
          Admin features are available until{" "}
          <strong>{formatTrialDate(user.adminAccess.expiresAt)}</strong>.
          User management and Super Admin controls remain restricted.
        </div>
      );
    }

    return (
      <div className="mb-5 rounded-lg border border-amber-200 bg-amber-50 px-4 py-3 text-sm text-amber-800 dark:border-amber-900/50 dark:bg-amber-900/20 dark:text-amber-200">
        <strong>Admin trial expired.</strong>{" "}
        Your ADMIN role is retained, but this account is now view-only.
        Contact a Super Admin to review access.
      </div>
    );
  }

  // Keep the app resilient while frontend and backend deployments roll out.
  if (!user.standardTrial) {
    return null;
  }

  if (user.standardTrial.active) {
    const includesAdminFeatures = user.role === "PLAYER";

    return (
      <div className="mb-5 rounded-lg border border-blue-200 bg-blue-50 px-4 py-3 text-sm text-blue-800 dark:border-blue-900/50 dark:bg-blue-900/20 dark:text-blue-200">
        <strong>
          {includesAdminFeatures
            ? "30-day trial with Admin features."
            : "30-day standard trial."}
        </strong>{" "}
        {user.standardTrial.daysRemaining} day
        {user.standardTrial.daysRemaining === 1 ? "" : "s"} remaining.
        Trial ends on{" "}
        <strong>{formatTrialDate(user.standardTrial.expiresAt)}</strong>.
        {includesAdminFeatures && (
          <>
            {" "}Admin-level cricket management features are enabled during this
            period. Super Admin and user-role management remain restricted.
          </>
        )}
      </div>
    );
  }

  return (
    <div className="mb-5 rounded-lg border border-gray-200 bg-gray-50 px-4 py-3 text-sm text-gray-700 dark:border-gray-800 dark:bg-white/[0.03] dark:text-gray-300">
      <strong>Standard trial ended.</strong>{" "}
      {user.role === "VIEWER"
        ? "Your account has standard view-only access."
        : "Your account has returned to standard PLAYER view permissions."}
      {" "}A Super Admin can promote a PLAYER account to a separate 90-day Admin trial.
    </div>
  );
}

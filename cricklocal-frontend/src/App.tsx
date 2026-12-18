import type React from "react";
import UserProfiles from "./pages/UserProfiles";
import {
  BrowserRouter as Router,
  Routes,
  Route,
  Navigate,
  useLocation,
} from "react-router";

import AppLayout from "./layout/AppLayout";
import { ScrollToTop } from "./components/common/ScrollToTop";

import SignIn from "./pages/AuthPages/SignIn";
import SignUp from "./pages/AuthPages/SignUp";
import NotFound from "./pages/OtherPage/NotFound";

import GlobalPlayers from "./pages/GlobalPlayers";
import LocalPlayers from "./pages/LocalPlayers";
import Home from "./pages/Dashboard/Home";
import Teams from "./pages/Teams";
import Players from "./pages/Players";
import PlayerRegistrations from "./pages/PlayerRegistrations";
import Series from "./pages/Series";
import SeriesDetails from "./pages/SeriesDetails";
import Matches from "./pages/Matches";
import PlaceholderPage from "./pages/PlaceholderPage";
import MatchPreparation from "./pages/MatchPreparation";
import ScoreOperator from "./pages/ScoreOperator";
import ScorecardDetails from "./pages/ScorecardDetails";
import ScoreDisplay from "./pages/ScoreDisplay/ScoreDisplay";
import ScoreOperatorAccess from "./pages/ScoreOperatorAccess";

import PlayerRegistration from "./pages/AuthPages/PlayerRegistration";
import LoginSuccess from "./pages/AuthPages/LoginSuccess";
import PlayerRegistrationConfirm from "./pages/AuthPages/PlayerRegistrationConfirm";

import { AuthProvider, useAuth } from "./context/AuthContext";
import AdminRoute from "./components/auth/AdminRoute";
import {PermissionProvider, usePermissions } from "./context/PermissionContext";

import type { PermissionAction } from "./api/types";

import PublicSeriesDisplay from "./pages/PublicSeriesDisplay";

import SuperAdminRoute from "./components/auth/SuperAdminRoute";
import UserPermissions from "./pages/SuperAdmin/UserPermissions";
import AdminUsers from "./pages/AdminUsers";

function AdminWorkspaceRoute({
  children,
}: {
  children: React.ReactNode;
}) {
  const { user } = useAuth();

  if (user?.role === "PLAYER") {
    return <Navigate to="/" replace />;
  }

  return <>{children}</>;
}

function AdminPromotionRoute({
  children,
}: {
  children: React.ReactNode;
}) {
  const { user, loading } = useAuth();

  if (loading) {
    return (
      <div className="flex min-h-screen items-center justify-center">
        <p className="text-sm text-gray-500">Checking admin access...</p>
      </div>
    );
  }

  const allowed =
    user?.role === "SUPER_ADMIN" ||
    (user?.role === "ADMIN" && user.adminAccess?.active === true);

  if (!allowed) {
    return <Navigate to="/" replace />;
  }

  return <>{children}</>;
}

function ProtectedRoute({ children }: { children: React.ReactNode }) {
  const { user, loading } = useAuth();

  if (loading) {
    return (
      <div className="flex min-h-screen items-center justify-center bg-gray-50 dark:bg-gray-900">
        <p className="text-sm text-gray-500 dark:text-gray-400">
          Loading CricketLocal...
        </p>
      </div>
    );
  }

  if (!user) {
    return <Navigate to="/signin" replace />;
  }

  return <>{children}</>;
}

type PermissionRequirement = {
  moduleKey: string;
  action?: PermissionAction;
};

function PermissionRoute({
  children,
  requirements,
}: {
  children: React.ReactNode;
  requirements: PermissionRequirement[];
}) {
  const { hasPermission, loading } = usePermissions();

  if (loading) {
    return (
      <div className="flex min-h-screen items-center justify-center">
        <p className="text-sm text-gray-500">
          Checking permissions...
        </p>
      </div>
    );
  }
  const allowed = requirements.every((requirement) =>
    hasPermission(
      requirement.moduleKey,
      requirement.action ?? "VIEW",
    ),
  );

  if (!allowed) {
    return (
      <div className="m-6 rounded-xl border border-error-200 bg-error-50 p-6 dark:border-error-500/20 dark:bg-error-500/10">
        <h3 className="font-semibold text-error-600 dark:text-error-400">
          Access Restricted
        </h3>
        <p className="mt-2 text-sm text-gray-600 dark:text-gray-400">
          You do not have permission to access this page.
          Please contact your administrator.
        </p>
      </div>
    );
  }

  return <>{children}</>;
}

function withViewPermission(
    moduleKey: string,
    element: React.ReactNode,
  ) {
    return (
      <PermissionRoute requirements={[{ moduleKey }]}>
        {element}
      </PermissionRoute>
    );
}

function AppContent() {
  const location = useLocation();

  /*
   * Score operator and score display pages must work without
   * normal CricketLocal authentication.
   *
   * Operator access uses the secure operator link + code.
   * Display access uses the secure display token.
   */
  const isScoreOperatorRoute =
    location.pathname.startsWith("/score/operator/") ||
    location.pathname.startsWith("/score/match/") ||
    location.pathname.startsWith("/score/display/");
  
  const isPublicSeriesRoute =
      location.pathname.startsWith("/series/public/");

  const bypassAuthentication =
      isScoreOperatorRoute || isPublicSeriesRoute;

  const routes = (
    <Routes>
      {/* Main Application */}
      <Route
        element={
          <ProtectedRoute>
            <AppLayout />
          </ProtectedRoute>
        }
      >
        <Route
          path="/"
          element={withViewPermission("DASHBOARD", <Home />)}
        />

        <Route path="/profile" element={<UserProfiles />} />

        {/* Manage */}
        <Route
          path="/teams"
          element={
            <AdminWorkspaceRoute>
              <PermissionRoute requirements={[{ moduleKey: "TEAMS" }]}>
                <Teams />
              </PermissionRoute>
            </AdminWorkspaceRoute>
          }
        />
        <Route
          path="/players"
          element={withViewPermission("PLAYERS", <Players />)}
        />
        <Route
          path="/global-players"
          element={
            <PermissionRoute requirements={[{ moduleKey: "GLOBAL_PLAYERS" }]}>
              <GlobalPlayers />
            </PermissionRoute>
          }
        />
        <Route
          path="/local-players"
          element={withViewPermission("LOCAL_PLAYERS", <LocalPlayers />)}
        />
        <Route
          path="/player-registrations"
          element={
            <AdminRoute>
              <PermissionRoute
                requirements={[{ moduleKey: "PLAYER_REGISTRATIONS" }]}
              >
                <PlayerRegistrations />
              </PermissionRoute>
            </AdminRoute>
          }
        />
        <Route
          path="/series"
          element={
            <AdminWorkspaceRoute>
              {withViewPermission("SERIES", <Series />)}
            </AdminWorkspaceRoute>
          }
        />
        <Route
          path="/series/:seriesId"
          element={
            <PermissionRoute requirements={[{ moduleKey: "SERIES" }]}>
              <SeriesDetails />
            </PermissionRoute>
          }
        />
        <Route
          path="/matches"
          element={
            <AdminWorkspaceRoute>
              {withViewPermission("MATCHES", <Matches />)}
            </AdminWorkspaceRoute>
          }
        />
        <Route
          path="/matches/:matchId"
          element={
            <PermissionRoute
              requirements={[
                { moduleKey: "MATCHES" },
                { moduleKey: "PLAYERS" },
                { moduleKey: "MATCH_PREPARATION" },
              ]}
            >
              <MatchPreparation />
            </PermissionRoute>
          }
        />
        <Route
          path="/scorecards/:matchId"
          element={withViewPermission("SCORECARDS", <ScorecardDetails />)}
        />
        {/* Match Center */}
        <Route
          path="/matches/upcoming"
          element={withViewPermission(
            "MATCH_CENTER",
            <PlaceholderPage
              title="Upcoming Matches"
              description="View scheduled and upcoming matches."
            />,
          )}
        />

        <Route
          path="/matches/live"
          element={withViewPermission(
            "MATCH_CENTER",
            <PlaceholderPage
              title="Live Matches"
              description="View matches currently in progress."
            />,
          )}
        />
                <Route
          path="/matches/history"
          element={
            <AdminWorkspaceRoute>
              {withViewPermission(
                "HISTORY",
                <PlaceholderPage
                  title="Match History"
                  description="Browse completed and historical matches."
                />,
              )}
            </AdminWorkspaceRoute>
          }
        />

        {/* Match */}
        <Route
          path="/live-scoring"
          element={withViewPermission(
            "LIVE_SCORING",
            <PlaceholderPage
              title="Live Scoring"
              description="Record ball-by-ball cricket scoring."
            />,
          )}
        />

        <Route
          path="/scorecards"
          element={
            <AdminWorkspaceRoute>
              {withViewPermission(
                "SCORECARDS",
                <PlaceholderPage
                  title="Scorecards"
                  description="View complete match scorecards and results."
                />,
              )}
            </AdminWorkspaceRoute>
          }
        />

        {/* Statistics */}
        <Route
          path="/statistics/batting"
          element={withViewPermission(
            "STATISTICS",
            <PlaceholderPage
              title="Batting Statistics"
              description="Explore batting statistics and performance."
            />,
          )}
        />

        <Route
          path="/statistics/bowling"
          element={withViewPermission(
            "STATISTICS",
            <PlaceholderPage
              title="Bowling Statistics"
              description="Explore bowling statistics and performance."
            />,
          )}
        />

        <Route
          path="/statistics/fielding"
          element={withViewPermission(
            "STATISTICS",
            <PlaceholderPage
              title="Fielding Statistics"
              description="Explore fielding statistics and performance."
            />,
          )}
        />

        <Route
          path="/statistics/leaderboards"
          element={withViewPermission(
            "LEADERBOARDS",
            <PlaceholderPage
              title="Leaderboards"
              description="View CricketLocal player leaderboards."
            />,
          )}
        />

        {/* History */}
        <Route
          path="/history/matches"
          element={
            <AdminWorkspaceRoute>
              {withViewPermission(
                "HISTORY",
                <PlaceholderPage
                  title="Match History"
                  description="Browse CricketLocal match history."
                />,
              )}
            </AdminWorkspaceRoute>
          }
        />

        <Route
          path="/history/players"
          element={
            <AdminWorkspaceRoute>
              {withViewPermission(
            "HISTORY",
            <PlaceholderPage
              title="Player History"
              description="Browse player match history and career activity."
            />,
              )}
            </AdminWorkspaceRoute>
          }
        />

        <Route
          path="/history/teams"
          element={
            <AdminWorkspaceRoute>
              {withViewPermission(
            "HISTORY",
            <PlaceholderPage
              title="Team History"
              description="Browse team history and past performances."
            />,
              )}
            </AdminWorkspaceRoute>
          }
        />

        {/* Settings */}
        <Route
          path="/settings"
          element={withViewPermission(
            "SETTINGS",
            <PlaceholderPage
              title="Settings"
              description="Configure CricketLocal application settings."
            />,
          )}
        />

        {/* Admin user promotion */}
        <Route
          path="/admin/users"
          element={
            <AdminPromotionRoute>
              <AdminUsers />
            </AdminPromotionRoute>
          }
        />

        {/* Super Admin */}
        <Route
          path="/admin/user-permissions"
          element={
            <SuperAdminRoute>
              <UserPermissions />
            </SuperAdminRoute>
          }
        />
      </Route>

      {/* Authentication */}
      <Route path="/signin" element={<SignIn />} />
      <Route path="/signup" element={<SignUp />} />
      <Route path="/login/success" element={<LoginSuccess />} />

      <Route
        path="/player-registration/:token"
        element={<PlayerRegistration />}
      />

      <Route
        path="/player-registration/confirm/:token"
        element={<PlayerRegistrationConfirm />}
      />

      {/* Score Operator */}
      <Route
        path="/score/operator/:accessToken"
        element={<ScoreOperatorAccess />}
      />

      <Route
        path="/score/match/:matchId"
        element={<ScoreOperator />}
      />

      {/* Score Display */}
      <Route
        path="/score/display/:displayToken"
        element={<ScoreDisplay />}
      />

      {/* Public Series Display */}
      <Route
        path="/series/public/:token"
        element={<PublicSeriesDisplay />}
      />

      {/* Fallback */}
      <Route path="*" element={<NotFound />} />
    </Routes>
  );

  /*
   * Operator and display routes bypass the normal AuthProvider.
   *
   * All other CricketLocal routes continue to use
   * the existing authentication system.
   */
  if (bypassAuthentication) {
    return routes;
  }

  return (
    <AuthProvider>
      <PermissionProvider>
        {routes}
      </PermissionProvider>
    </AuthProvider>
  );
}

export default function App() {
  return (
    <Router>
      <ScrollToTop />
      <AppContent />
    </Router>
  );
}
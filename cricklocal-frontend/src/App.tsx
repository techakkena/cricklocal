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
import PlayerDistribution from "./pages/PlayerDistribution";
import PublicLivePlayerDistribution from "./pages/PublicLivePlayerDistribution";
import Players from "./pages/Players";
import PlayerRegistrations from "./pages/PlayerRegistrations";
import Series from "./pages/Series";
import SeriesDetails from "./pages/SeriesDetails";
import SeriesDiscovery from "./pages/SeriesDiscovery";
import Matches from "./pages/Matches";
import {
  MatchDirectoryPage,
  PlayerHistoryPage,
  TeamHistoryPage,
} from "./pages/NavigationPages";
import DetailedStatisticsPage from "./pages/DetailedStatisticsPage";
import MatchPreparation from "./pages/MatchPreparation";
import ScoreOperator from "./pages/ScoreOperator";
import ScorecardDetails from "./pages/ScorecardDetails";
import ScoreDisplay from "./pages/ScoreDisplay/ScoreDisplay";
import ScoreOperatorAccess from "./pages/ScoreOperatorAccess";
import AwardPointRules from "./pages/AwardPointRules";

import PlayerRegistration from "./pages/AuthPages/PlayerRegistration";
import LoginSuccess from "./pages/AuthPages/LoginSuccess";
import PlayerRegistrationConfirm from "./pages/AuthPages/PlayerRegistrationConfirm";

import { AuthProvider, useAuth } from "./context/AuthContext";
import AdminRoute from "./components/auth/AdminRoute";
import {PermissionProvider, usePermissions } from "./context/PermissionContext";

import type { PermissionAction } from "./api/types";

import PublicSeriesDisplay from "./pages/PublicSeriesDisplay";
import PublicTeamRoster from "./pages/PublicTeamRoster";

import SuperAdminRoute from "./components/auth/SuperAdminRoute";
import UserPermissions from "./pages/SuperAdmin/UserPermissions";
import AdminUsers from "./pages/AdminUsers";
import PublicDemo from "./pages/SuperAdmin/PublicDemo";
import PublicDemoEntry from "./pages/PublicDemoEntry";

function NonDemoRoute({ children }: { children: React.ReactNode }) {
  const { user, loading } = useAuth();

  if (loading) {
    return null;
  }

  if (user?.demoAccount) {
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

function ScorecardDetailsRoute() {
  const { hasPermission, loading } = usePermissions();

  if (loading) {
    return (
      <div className="p-6 text-sm text-gray-500">
        Checking scorecard permissions...
      </div>
    );
  }

  return (
    <ScorecardDetails
      canEditAwards={hasPermission("MATCHES", "EDIT")}
    />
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

  const isPublicTeamRosterRoute =
      location.pathname.startsWith("/teams/public/");

  const isPublicPlayerDistributionRoute =
      location.pathname.startsWith("/player-distribution/live/");

  const isPublicDemoEntry = location.pathname === "/demo";

  const bypassAuthentication =
      isScoreOperatorRoute || isPublicSeriesRoute
      || isPublicTeamRosterRoute || isPublicPlayerDistributionRoute
      || isPublicDemoEntry;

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
            
              <PermissionRoute requirements={[{ moduleKey: "TEAMS" }]}>
                <Teams />
              </PermissionRoute>
            
          }
        />
        <Route
          path="/player-distribution"
          element={
            <PermissionRoute requirements={[{ moduleKey: "TEAMS" }]}>
              <PlayerDistribution />
            </PermissionRoute>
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
            <NonDemoRoute>
              <AdminRoute>
                <PermissionRoute
                  requirements={[{ moduleKey: "PLAYER_REGISTRATIONS" }]}
                >
                  <PlayerRegistrations />
                </PermissionRoute>
              </AdminRoute>
            </NonDemoRoute>
          }
        />
        <Route
          path="/series"
          element={withViewPermission("SERIES", <Series />)}
        />
        <Route path="/series/explore" element={<SeriesDiscovery />} />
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
          element={withViewPermission("MATCHES", <Matches />)}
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
          element={withViewPermission("SCORECARDS", <ScorecardDetailsRoute />)}
        />
        {/* Match Center */}
        <Route
          path="/matches/upcoming"
          element={
            <PermissionRoute requirements={[
              { moduleKey: "MATCH_CENTER" },
              { moduleKey: "MATCHES" },
              { moduleKey: "PLAYERS" },
              { moduleKey: "MATCH_PREPARATION" },
            ]}>
              <MatchDirectoryPage mode="upcoming" />
            </PermissionRoute>
          }
        />
        <Route
          path="/matches/live"
          element={
            <PermissionRoute requirements={[
              { moduleKey: "MATCH_CENTER" },
              { moduleKey: "MATCHES" },
              { moduleKey: "LIVE_SCORING" },
            ]}>
              <MatchDirectoryPage mode="live" />
            </PermissionRoute>
          }
        />
        <Route
          path="/matches/history"
          element={
            <PermissionRoute requirements={[
              { moduleKey: "HISTORY" },
              { moduleKey: "SCORECARDS" },
            ]}>
              <MatchDirectoryPage mode="history" />
            </PermissionRoute>
          }
        />

        <Route
          path="/matches/performance-points"
          element={
            <PermissionRoute requirements={[{ moduleKey: "MATCH_CENTER" }]}>
              <AwardPointRules />
            </PermissionRoute>
          }
        />
        {/* Live Scoring and Scorecards */}
        <Route
          path="/live-scoring"
          element={
            <PermissionRoute requirements={[
              { moduleKey: "LIVE_SCORING" },
              { moduleKey: "MATCHES" },
            ]}>
              <MatchDirectoryPage mode="live-scoring" />
            </PermissionRoute>
          }
        />
        <Route
          path="/scorecards"
          element={
            <PermissionRoute requirements={[
              { moduleKey: "SCORECARDS" },
              { moduleKey: "MATCHES" },
            ]}>
              <MatchDirectoryPage mode="scorecards" />
            </PermissionRoute>
          }
        />

        {/* Statistics and Leaderboards */}
        <Route
          path="/statistics/batting"
          element={
            <PermissionRoute requirements={[
              { moduleKey: "STATISTICS" },
              { moduleKey: "LEADERBOARDS" },
            ]}>
              <DetailedStatisticsPage kind="batting" />
            </PermissionRoute>
          }
        />
        <Route
          path="/statistics/bowling"
          element={
            <PermissionRoute requirements={[
              { moduleKey: "STATISTICS" },
              { moduleKey: "LEADERBOARDS" },
            ]}>
              <DetailedStatisticsPage kind="bowling" />
            </PermissionRoute>
          }
        />
        <Route
          path="/statistics/fielding"
          element={
            <PermissionRoute requirements={[
              { moduleKey: "STATISTICS" },
              { moduleKey: "LEADERBOARDS" },
            ]}>
              <DetailedStatisticsPage kind="fielding" />
            </PermissionRoute>
          }
        />
        <Route
          path="/statistics/leaderboards"
          element={
            <PermissionRoute requirements={[
              { moduleKey: "STATISTICS" },
              { moduleKey: "LEADERBOARDS" },
            ]}>
              <DetailedStatisticsPage kind="all" />
            </PermissionRoute>
          }
        />

        {/* History */}
        <Route
          path="/history/matches"
          element={
            <PermissionRoute requirements={[
              { moduleKey: "HISTORY" },
              { moduleKey: "SCORECARDS" },
            ]}>
              <MatchDirectoryPage mode="history" />
            </PermissionRoute>
          }
        />
        <Route
          path="/history/players"
          element={
            <PermissionRoute requirements={[
              { moduleKey: "HISTORY" },
              { moduleKey: "PLAYERS" },
            ]}>
              <PlayerHistoryPage />
            </PermissionRoute>
          }
        />
        <Route
          path="/history/teams"
          element={
            <PermissionRoute requirements={[
              { moduleKey: "HISTORY" },
              { moduleKey: "TEAMS" },
            ]}>
              <TeamHistoryPage />
            </PermissionRoute>
          }
        />

        {/* Settings now takes users to their real account profile. */}
        <Route path="/settings" element={<Navigate to="/profile" replace />} />

        {/* Admin user promotion */}
        <Route
          path="/admin/users"
          element={
            <SuperAdminRoute>
              <AdminUsers />
            </SuperAdminRoute>
          }
        />

        {/* Super Admin */}
        <Route
          path="/admin/public-demo"
          element={
            <SuperAdminRoute>
              <PublicDemo />
            </SuperAdminRoute>
          }
        />
        <Route
          path="/admin/user-permissions"
          element={
            <SuperAdminRoute>
              <UserPermissions />
            </SuperAdminRoute>
          }
        />
      </Route>

      {/* Authentication and direct public demo entry */}
      <Route path="/demo" element={<PublicDemoEntry />} />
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

      {/* Public Live Player Distribution */}
      <Route
        path="/player-distribution/live/:token"
        element={<PublicLivePlayerDistribution />}
      />

      {/* Public Team & Player Directory */}
      <Route
        path="/teams/public/:token"
        element={<PublicTeamRoster />}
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

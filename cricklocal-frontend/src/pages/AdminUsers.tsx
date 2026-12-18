import { useEffect, useMemo, useState } from "react";
import {
  getEligiblePlayersForAdminPromotion,
  promotePlayerToAdmin,
} from "../api/adminUsersApi";
import type { AdminPromotionCandidate } from "../api/adminUsersApi";

export default function AdminUsers() {
  const [players, setPlayers] = useState<AdminPromotionCandidate[]>([]);
  const [search, setSearch] = useState("");
  const [loading, setLoading] = useState(true);
  const [promotingUserId, setPromotingUserId] = useState<number | null>(null);
  const [error, setError] = useState("");
  const [message, setMessage] = useState("");

  async function loadPlayers() {
    setLoading(true);
    setError("");

    try {
      const result = await getEligiblePlayersForAdminPromotion();
      setPlayers(result);
    } catch (err) {
      setError(
        err instanceof Error ? err.message : "Failed to load eligible players."
      );
    } finally {
      setLoading(false);
    }
  }

  useEffect(() => {
    void loadPlayers();
  }, []);

  const filteredPlayers = useMemo(() => {
    const query = search.trim().toLowerCase();
    if (!query) return players;

    return players.filter((player) =>
      player.displayName.toLowerCase().includes(query)
      || (player.email ?? "").toLowerCase().includes(query)
    );
  }, [players, search]);

  async function handlePromote(player: AdminPromotionCandidate) {
    const confirmed = window.confirm(
      `Promote ${player.displayName} to ADMIN? They will receive an active Admin entitlement and administrative access.`
    );
    if (!confirmed) return;

    setPromotingUserId(player.userId);
    setError("");
    setMessage("");

    try {
      await promotePlayerToAdmin(player.userId);
      setPlayers((current) =>
        current.filter((item) => item.userId !== player.userId)
      );
      setMessage(
        `${player.displayName} is now an ADMIN. They should refresh CricketLocal or sign in again to load the new role.`
      );
    } catch (err) {
      setError(
        err instanceof Error ? err.message : "Failed to promote this player."
      );
    } finally {
      setPromotingUserId(null);
    }
  }

  return (
    <div className="space-y-6">
      <div className="flex flex-col gap-3 sm:flex-row sm:items-end sm:justify-between">
        <div>
          <p className="text-sm text-gray-500 dark:text-gray-400">
            Administration / User Management
          </p>
          <h1 className="mt-1 text-2xl font-semibold text-gray-900 dark:text-white">
            Promote Players to Admin
          </h1>
          <p className="mt-2 max-w-2xl text-sm text-gray-500 dark:text-gray-400">
            Select an active PLAYER account and promote it to ADMIN. The
            promoted account receives an active Admin entitlement. Only
            Super Admin can manage Super Admin accounts.
          </p>
        </div>

        <button
          type="button"
          onClick={() => void loadPlayers()}
          disabled={loading || promotingUserId !== null}
          className="inline-flex h-10 items-center justify-center rounded-lg border border-gray-300 bg-white px-4 text-sm font-medium text-gray-700 hover:bg-gray-50 disabled:cursor-not-allowed disabled:opacity-50 dark:border-gray-700 dark:bg-gray-900 dark:text-gray-200 dark:hover:bg-white/[0.04]"
        >
          Refresh list
        </button>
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

      <div className="overflow-hidden rounded-xl border border-gray-200 bg-white dark:border-gray-800 dark:bg-white/[0.03]">
        <div className="border-b border-gray-200 p-5 dark:border-gray-800">
          <div className="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
            <div>
              <h2 className="text-base font-semibold text-gray-900 dark:text-white">
                Eligible Player Accounts
              </h2>
              <p className="mt-1 text-xs text-gray-500 dark:text-gray-400">
                {players.length} active PLAYER account{players.length === 1 ? "" : "s"} available
              </p>
            </div>
            <input
              type="search"
              value={search}
              onChange={(event) => setSearch(event.target.value)}
              placeholder="Search name or email..."
              className="h-10 w-full rounded-lg border border-gray-300 bg-white px-3 text-sm text-gray-800 outline-none focus:border-brand-500 sm:max-w-xs dark:border-gray-700 dark:bg-gray-900 dark:text-white"
            />
          </div>
        </div>

        {loading ? (
          <div className="px-5 py-12 text-center text-sm text-gray-500">
            Loading eligible players...
          </div>
        ) : filteredPlayers.length === 0 ? (
          <div className="px-5 py-12 text-center">
            <p className="text-sm font-medium text-gray-700 dark:text-gray-200">
              {players.length === 0 ? "No eligible PLAYER accounts found." : "No players match your search."}
            </p>
            <p className="mt-1 text-xs text-gray-500 dark:text-gray-400">
              Only active, registered PLAYER accounts can be promoted.
            </p>
          </div>
        ) : (
          <div className="overflow-x-auto">
            <table className="min-w-full divide-y divide-gray-200 dark:divide-gray-800">
              <thead className="bg-gray-50 dark:bg-white/[0.02]">
                <tr>
                  <th className="px-5 py-3 text-left text-xs font-semibold uppercase tracking-wide text-gray-500">
                    Player
                  </th>
                  <th className="px-5 py-3 text-left text-xs font-semibold uppercase tracking-wide text-gray-500">
                    Current Role
                  </th>
                  <th className="px-5 py-3 text-right text-xs font-semibold uppercase tracking-wide text-gray-500">
                    Action
                  </th>
                </tr>
              </thead>
              <tbody className="divide-y divide-gray-100 dark:divide-gray-800">
                {filteredPlayers.map((player) => (
                  <tr key={player.userId}>
                    <td className="px-5 py-4">
                      <div className="text-sm font-medium text-gray-900 dark:text-white">
                        {player.displayName}
                      </div>
                      <div className="mt-0.5 text-xs text-gray-500 dark:text-gray-400">
                        {player.email || "No email available"}
                      </div>
                      <div className="mt-1 text-[11px] text-gray-400">
                        User ID: {player.userId}
                      </div>
                    </td>
                    <td className="px-5 py-4">
                      <span className="inline-flex rounded-full bg-gray-100 px-2.5 py-1 text-xs font-semibold text-gray-600 dark:bg-gray-800 dark:text-gray-300">
                        PLAYER
                      </span>
                    </td>
                    <td className="px-5 py-4 text-right">
                      <button
                        type="button"
                        onClick={() => void handlePromote(player)}
                        disabled={promotingUserId !== null}
                        className="inline-flex h-9 items-center justify-center rounded-lg bg-brand-500 px-3 text-xs font-semibold text-white hover:bg-brand-600 disabled:cursor-not-allowed disabled:opacity-50"
                      >
                        {promotingUserId === player.userId
                          ? "Promoting..."
                          : "Make Admin"}
                      </button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>
    </div>
  );
}

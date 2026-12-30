import { useEffect, useMemo, useState } from "react";
import PageMeta from "../components/common/PageMeta";
import { useAuth } from "../context/AuthContext";
import {
  AwardPointRule,
  getAwardPointRules,
  updateAwardPointRules,
} from "../api/awardPointRulesApi";

type RuleDraft = {
  pointsPerUnit: string;
  enabled: boolean;
};

type RuleDrafts = Record<string, RuleDraft>;

function toDraft(rule: AwardPointRule): RuleDraft {
  return {
    pointsPerUnit: String(rule.pointsPerUnit),
    enabled: rule.enabled,
  };
}

function formatPoints(value: number): string {
  const formatted = Number(value).toFixed(2);
  return value > 0 ? `+${formatted}` : formatted;
}

export default function AwardPointRules() {
  const { user } = useAuth();
  const isSuperAdmin = user?.role === "SUPER_ADMIN";
  const [rules, setRules] = useState<AwardPointRule[]>([]);
  const [drafts, setDrafts] = useState<RuleDrafts>({});
  const [addRuleKey, setAddRuleKey] = useState("");
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState("");
  const [message, setMessage] = useState("");

  useEffect(() => {
    void loadRules();
  }, []);

  async function loadRules() {
    try {
      setLoading(true);
      setError("");
      const response = await getAwardPointRules();
      setRules(response);
      setDrafts({});
    } catch (err) {
      console.error(err);
      setError(err instanceof Error ? err.message : "Failed to load award point rules.");
    } finally {
      setLoading(false);
    }
  }

  function draftFor(rule: AwardPointRule): RuleDraft {
    return drafts[rule.ruleKey] ?? toDraft(rule);
  }

  function updateDraft(rule: AwardPointRule, patch: Partial<RuleDraft>) {
    setDrafts((current) => ({
      ...current,
      [rule.ruleKey]: {
        ...draftFor(rule),
        ...patch,
      },
    }));
    setMessage("");
    setError("");
  }

  const changedRules = useMemo(() => rules.filter((rule) => {
    const draft = drafts[rule.ruleKey];
    return draft !== undefined
      && (draft.enabled !== rule.enabled
        || draft.pointsPerUnit.trim() !== String(rule.pointsPerUnit));
  }), [rules, drafts]);

  const displayedRules = rules.filter((rule) => draftFor(rule).enabled);
  const availableRules = rules.filter((rule) => !rule.mandatory && !draftFor(rule).enabled);
  const mandatoryCount = displayedRules.filter((rule) => rule.mandatory).length;

  function addCriterion() {
    if (!addRuleKey) return;
    const selected = rules.find((rule) => rule.ruleKey === addRuleKey);
    if (!selected || selected.mandatory) return;
    updateDraft(selected, { enabled: true });
    setAddRuleKey("");
  }

  function discardChanges() {
    setDrafts({});
    setMessage("");
    setError("");
  }

  async function saveChanges() {
    if (!isSuperAdmin || changedRules.length === 0) return;

    try {
      const requests = changedRules.map((rule) => {
        const draft = draftFor(rule);
        if (!draft.pointsPerUnit.trim() || !Number.isFinite(Number(draft.pointsPerUnit))) {
          throw new Error(`Enter a valid points value for ${rule.displayName}.`);
        }
        return {
          ruleKey: rule.ruleKey,
          pointsPerUnit: Number(draft.pointsPerUnit),
          enabled: draft.enabled,
        };
      });

      setSaving(true);
      setError("");
      setMessage("");
      const updated = await updateAwardPointRules(requests);
      setRules(updated);
      setDrafts({});
      setMessage("Performance point rules saved. New award recommendations will use these values.");
    } catch (err) {
      console.error(err);
      setError(err instanceof Error ? err.message : "Failed to save performance point rules.");
    } finally {
      setSaving(false);
    }
  }

  return (
    <>
      <PageMeta
        title="Performance Points | CrickLocal"
        description="View and configure the performance points used by player award recommendations"
      />
      <div className="mx-auto max-w-6xl space-y-6">
        <div>
          <div className="mb-2 flex items-center gap-2 text-sm text-gray-500 dark:text-gray-400">
            <span>Match Center</span>
            <span>/</span>
            <span>Performance Points</span>
          </div>
          <div className="flex flex-col gap-3 sm:flex-row sm:items-end sm:justify-between">
            <div>
              <h1 className="text-2xl font-semibold text-gray-900 dark:text-white">Performance Points</h1>
              <p className="mt-1 max-w-3xl text-sm text-gray-500 dark:text-gray-400">
                These values calculate the recommendation guide score for Man of the Match and Man of the Series. The organiser still makes the final award selection.
              </p>
            </div>
            {isSuperAdmin && (
              <div className="rounded-lg border border-brand-200 bg-brand-50 px-3 py-2 text-xs font-semibold text-brand-700 dark:border-brand-900/40 dark:bg-brand-500/10 dark:text-brand-300">
                Super Admin editing enabled
              </div>
            )}
          </div>
        </div>

        {message && <div className="rounded-lg border border-green-200 bg-green-50 px-4 py-3 text-sm text-green-700 dark:border-green-900/40 dark:bg-green-900/10 dark:text-green-400">{message}</div>}
        {error && <div className="rounded-lg border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-700 dark:border-red-900/40 dark:bg-red-900/10 dark:text-red-400">{error}</div>}

        <section className="rounded-2xl border border-gray-200 bg-white p-5 dark:border-gray-800 dark:bg-white/[0.03]">
          <div className="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
            <div>
              <h2 className="text-lg font-semibold text-gray-900 dark:text-white">Active scoring criteria</h2>
              <p className="mt-1 text-sm text-gray-500 dark:text-gray-400">
                Points are applied once for each recorded run, wicket, event, or conceded unit shown below.
              </p>
            </div>
            <div className="flex flex-wrap gap-2 text-xs">
              <span className="rounded-full bg-gray-100 px-3 py-1.5 font-semibold text-gray-700 dark:bg-gray-800 dark:text-gray-300">{displayedRules.length} active</span>
              <span className="rounded-full bg-blue-50 px-3 py-1.5 font-semibold text-blue-700 dark:bg-blue-900/30 dark:text-blue-300">{mandatoryCount} required</span>
            </div>
          </div>

          {isSuperAdmin && (
            <div className="mt-5 flex flex-col gap-2 sm:flex-row">
              <select
                value={addRuleKey}
                onChange={(event) => setAddRuleKey(event.target.value)}
                disabled={saving || availableRules.length === 0}
                className="min-w-0 flex-1 rounded-lg border border-gray-300 bg-white px-3 py-2.5 text-sm text-gray-800 dark:border-gray-700 dark:bg-gray-900 dark:text-white"
              >
                <option value="">Choose an additional criterion...</option>
                {availableRules.map((rule) => <option key={rule.ruleKey} value={rule.ruleKey}>{rule.displayName}</option>)}
              </select>
              <button
                type="button"
                onClick={addCriterion}
                disabled={!addRuleKey || saving}
                className="rounded-lg border border-brand-300 px-4 py-2.5 text-sm font-semibold text-brand-700 hover:bg-brand-50 disabled:cursor-not-allowed disabled:opacity-50 dark:border-brand-800 dark:text-brand-300 dark:hover:bg-brand-500/10"
              >
                Add criterion
              </button>
            </div>
          )}

          {loading ? (
            <div className="py-12 text-center text-sm text-gray-500 dark:text-gray-400">Loading performance point rules...</div>
          ) : displayedRules.length === 0 ? (
            <div className="py-12 text-center text-sm text-gray-500 dark:text-gray-400">No active criteria are configured.</div>
          ) : (
            <div className="mt-5 overflow-x-auto">
              <table className="w-full min-w-[680px]">
                <thead>
                  <tr className="border-b border-gray-200 text-left dark:border-gray-800">
                    <th className="px-3 py-3 text-xs font-semibold uppercase tracking-wide text-gray-500 dark:text-gray-400">Performance criterion</th>
                    <th className="px-3 py-3 text-right text-xs font-semibold uppercase tracking-wide text-gray-500 dark:text-gray-400">Points per unit</th>
                    <th className="px-3 py-3 text-center text-xs font-semibold uppercase tracking-wide text-gray-500 dark:text-gray-400">Type</th>
                    {isSuperAdmin && <th className="px-3 py-3 text-right text-xs font-semibold uppercase tracking-wide text-gray-500 dark:text-gray-400">Action</th>}
                  </tr>
                </thead>
                <tbody>
                  {displayedRules.map((rule) => {
                    const draft = draftFor(rule);
                    return (
                      <tr key={rule.ruleKey} className="border-b border-gray-100 last:border-b-0 dark:border-gray-800">
                        <td className="px-3 py-4">
                          <div className="text-sm font-semibold text-gray-900 dark:text-white">{rule.displayName}</div>
                          <div className="mt-0.5 text-[11px] text-gray-400">{rule.ruleKey}</div>
                        </td>
                        <td className="px-3 py-4 text-right">
                          {isSuperAdmin ? (
                            <input
                              type="number"
                              step="0.25"
                              min="-100000"
                              max="100000"
                              value={draft.pointsPerUnit}
                              onChange={(event) => updateDraft(rule, { pointsPerUnit: event.target.value })}
                              disabled={saving}
                              aria-label={`Points per unit for ${rule.displayName}`}
                              className="w-32 rounded-lg border border-gray-300 bg-white px-3 py-2 text-right text-sm text-gray-900 outline-none focus:border-brand-500 dark:border-gray-700 dark:bg-gray-900 dark:text-white"
                            />
                          ) : (
                            <span className="text-sm font-semibold tabular-nums text-gray-900 dark:text-white">{formatPoints(Number(rule.pointsPerUnit))}</span>
                          )}
                        </td>
                        <td className="px-3 py-4 text-center">
                          <span className={`rounded-full px-2.5 py-1 text-[10px] font-semibold ${rule.mandatory ? "bg-blue-50 text-blue-700 dark:bg-blue-900/30 dark:text-blue-300" : "bg-gray-100 text-gray-600 dark:bg-gray-800 dark:text-gray-300"}`}>
                            {rule.mandatory ? "Required" : "Additional"}
                          </span>
                        </td>
                        {isSuperAdmin && (
                          <td className="px-3 py-4 text-right">
                            {rule.mandatory ? (
                              <span className="text-xs text-gray-400">Cannot remove</span>
                            ) : (
                              <button
                                type="button"
                                onClick={() => updateDraft(rule, { enabled: false })}
                                disabled={saving}
                                className="text-xs font-semibold text-red-600 hover:underline disabled:opacity-50 dark:text-red-400"
                              >
                                Remove
                              </button>
                            )}
                          </td>
                        )}
                      </tr>
                    );
                  })}
                </tbody>
              </table>
            </div>
          )}
        </section>

        {isSuperAdmin && (
          <div className="sticky bottom-4 flex flex-col gap-3 rounded-xl border border-brand-200 bg-white/95 p-4 shadow-lg backdrop-blur dark:border-brand-900/40 dark:bg-gray-900/95 sm:flex-row sm:items-center sm:justify-between">
            <div>
              <div className="text-sm font-semibold text-gray-900 dark:text-white">{changedRules.length > 0 ? "Unsaved performance point changes" : "Scoring configuration"}</div>
              <div className="mt-1 text-xs text-gray-500 dark:text-gray-400">
                {changedRules.length > 0 ? `${changedRules.length} rule change(s) pending.` : "Update point values or add supported scorecard criteria."}
              </div>
            </div>
            <div className="flex gap-3">
              <button type="button" onClick={discardChanges} disabled={changedRules.length === 0 || saving} className="rounded-lg border border-gray-300 px-4 py-2.5 text-sm font-medium text-gray-700 hover:bg-gray-50 disabled:opacity-40 dark:border-gray-700 dark:text-gray-300 dark:hover:bg-white/[0.04]">Discard</button>
              <button type="button" onClick={saveChanges} disabled={changedRules.length === 0 || saving} className="rounded-lg bg-brand-500 px-5 py-2.5 text-sm font-semibold text-white hover:bg-brand-600 disabled:opacity-40">
                {saving ? "Saving..." : "Save Changes"}
              </button>
            </div>
          </div>
        )}

        <p className="text-xs leading-5 text-gray-500 dark:text-gray-400">
          Required criteria cannot be removed. Additional criteria can be enabled or removed by Super Admin. Available additional metrics are limited to statistics already recorded in CricketLocal scorecards. Rule changes affect future award recommendation scores; previously finalised award selections are not changed.
        </p>
      </div>
    </>
  );
}
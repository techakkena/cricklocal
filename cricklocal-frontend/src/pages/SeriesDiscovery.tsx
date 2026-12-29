import { useEffect, useState, type FormEvent } from "react";
import { Link, useLocation } from "react-router";
import PageMeta from "../components/common/PageMeta";
import { searchPublicSeries } from "../api/seriesApi";
import type { PublicSeriesSearchResult } from "../api/seriesApi";

function formatDate(value: string | null) {
  if (!value) return "Date not announced";
  const date = new Date(`${value}T00:00:00`);
  if (Number.isNaN(date.getTime())) return "Date not announced";
  return new Intl.DateTimeFormat("en-IN", {
    day: "2-digit",
    month: "short",
    year: "numeric",
  }).format(date);
}

function formatDateTime(value: string | null) {
  if (!value) return "Schedule not set";
  const date = new Date(value);
  if (Number.isNaN(date.getTime())) return "Schedule not set";
  return new Intl.DateTimeFormat("en-IN", {
    day: "2-digit",
    month: "short",
    year: "numeric",
    hour: "numeric",
    minute: "2-digit",
  }).format(date);
}

export default function SeriesDiscovery() {
  const location = useLocation();
  const [query, setQuery] = useState("");
  const [results, setResults] = useState<PublicSeriesSearchResult[]>([]);
  const [loading, setLoading] = useState(false);
  const [searched, setSearched] = useState(false);
  const [error, setError] = useState("");

  useEffect(() => {
    const requestedQuery = new URLSearchParams(location.search).get("q")?.trim() ?? "";
    if (!requestedQuery) {
      setQuery("");
      setResults([]);
      setSearched(false);
      setError("");
      return;
    }

    let active = true;
    setQuery(requestedQuery);
    setLoading(true);
    setError("");
    setSearched(false);

    searchPublicSeries(requestedQuery)
      .then((response) => {
        if (active) {
          setResults(response);
          setSearched(true);
        }
      })
      .catch((err) => {
        if (active) {
          setResults([]);
          setError(err instanceof Error ? err.message : "Unable to search public series.");
        }
      })
      .finally(() => {
        if (active) setLoading(false);
      });

    return () => {
      active = false;
    };
  }, [location.search]);

  async function handleSearch(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const normalizedQuery = query.trim();
    if (normalizedQuery.length < 2) {
      setError("Enter at least 2 characters to search.");
      setResults([]);
      setSearched(false);
      return;
    }

    try {
      setLoading(true);
      setError("");
      const response = await searchPublicSeries(normalizedQuery);
      setResults(response);
      setSearched(true);
    } catch (err) {
      setResults([]);
      setSearched(false);
      setError(err instanceof Error ? err.message : "Unable to search public series.");
    } finally {
      setLoading(false);
    }
  }

  return (
    <>
      <PageMeta
        title="Explore Series | CrickLocal"
        description="Search publicly shared CrickLocal series and matches."
      />
      <div className="mx-auto max-w-5xl space-y-6">
        <header>
          <h1 className="text-2xl font-semibold text-gray-900 dark:text-white">
            Explore Series
          </h1>
          <p className="mt-2 text-sm text-gray-500 dark:text-gray-400">
            Search by series name or match name to view tournament details, fixtures, results and leaderboards.
          </p>
        </header>

        <form
          onSubmit={handleSearch}
          className="flex flex-col gap-3 rounded-2xl border border-gray-200 bg-white p-4 shadow-sm sm:flex-row dark:border-gray-800 dark:bg-white/[0.03]"
        >
          <input
            type="search"
            value={query}
            onChange={(event) => setQuery(event.target.value)}
            placeholder="Enter a series name or match name..."
            aria-label="Search series or match name"
            className="min-w-0 flex-1 rounded-lg border border-gray-300 bg-transparent px-4 py-3 text-sm text-gray-800 outline-none focus:border-brand-500 dark:border-gray-700 dark:text-white"
          />
          <button
            type="submit"
            disabled={loading}
            className="rounded-lg bg-brand-600 px-6 py-3 text-sm font-semibold text-white transition hover:bg-brand-700 disabled:cursor-not-allowed disabled:opacity-60"
          >
            {loading ? "Searching..." : "Search"}
          </button>
        </form>

        <p className="text-xs text-gray-500 dark:text-gray-400">
          Search results include only series whose administrators have enabled Public Access. Private workspace series are not listed.
        </p>

        {error && (
          <div className="rounded-xl border border-red-200 bg-red-50 p-4 text-sm text-red-700 dark:border-red-900/40 dark:bg-red-950/20 dark:text-red-300">
            {error}
          </div>
        )}

        {loading && (
          <p className="py-8 text-center text-sm text-gray-500">Searching published series...</p>
        )}

        {!loading && searched && results.length === 0 && (
          <div className="rounded-2xl border border-gray-200 bg-white p-8 text-center dark:border-gray-800 dark:bg-white/[0.03]">
            <h2 className="font-semibold text-gray-800 dark:text-white">No published series found</h2>
            <p className="mt-2 text-sm text-gray-500 dark:text-gray-400">
              Try another series or match name. A series appears here after its administrator enables Public Access.
            </p>
          </div>
        )}

        {!loading && results.length > 0 && (
          <div className="space-y-4">
            <p className="text-sm text-gray-500 dark:text-gray-400">
              Found {results.length} published {results.length === 1 ? "series" : "series"}.
            </p>
            {results.map((item) => (
              <article
                key={item.seriesId}
                className="rounded-2xl border border-gray-200 bg-white p-5 shadow-sm dark:border-gray-800 dark:bg-white/[0.03]"
              >
                <div className="flex flex-col gap-4 sm:flex-row sm:items-start sm:justify-between">
                  <div className="min-w-0 flex-1">
                    <div className="flex flex-wrap items-center gap-2">
                      <h2 className="text-lg font-semibold text-gray-900 dark:text-white">
                        {item.seriesName}
                      </h2>
                      <span className="rounded-full bg-gray-100 px-3 py-1 text-xs font-semibold text-gray-700 dark:bg-gray-800 dark:text-gray-200">
                        {item.status}
                      </span>
                    </div>
                    <p className="mt-1 text-sm text-gray-500 dark:text-gray-400">
                      {formatDate(item.startDate)}{item.endDate ? ` â€“ ${formatDate(item.endDate)}` : ""}
                    </p>
                    {item.matchingMatches.length > 0 && (
                      <div className="mt-4 space-y-2">
                        <p className="text-xs font-semibold uppercase tracking-wide text-gray-500 dark:text-gray-400">
                          Matching matches
                        </p>
                        {item.matchingMatches.map((match) => (
                          <div key={match.matchId} className="rounded-lg bg-gray-50 px-3 py-2 dark:bg-gray-900/60">
                            <div className="flex flex-wrap items-center justify-between gap-2">
                              <p className="text-sm font-medium text-gray-800 dark:text-gray-100">
                                {match.matchName}
                                {match.matchNumber ? ` Â· Match ${match.matchNumber}` : ""}
                              </p>
                              <span className="text-xs text-gray-500 dark:text-gray-400">{match.status}</span>
                            </div>
                            <p className="mt-1 text-xs text-gray-500 dark:text-gray-400">
                              {formatDateTime(match.scheduledAt)}{match.venue ? ` Â· ${match.venue}` : ""}
                            </p>
                          </div>
                        ))}
                      </div>
                    )}
                  </div>
                  <Link
                    to={`/series/public/${encodeURIComponent(item.accessToken)}`}
                    className="inline-flex shrink-0 items-center justify-center rounded-lg bg-brand-600 px-5 py-3 text-sm font-semibold text-white transition hover:bg-brand-700"
                  >
                    View series details
                  </Link>
                </div>
              </article>
            ))}
          </div>
        )}
      </div>
    </>
  );
}
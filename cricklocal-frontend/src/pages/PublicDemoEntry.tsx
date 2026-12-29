import { useEffect, useState } from "react";
import { Link } from "react-router";
import PageMeta from "../components/common/PageMeta";
import { apiPost } from "../api/apiClient";

let demoLoginRequest: Promise<void> | null = null;

function startDemoSession(): Promise<void> {
  if (!demoLoginRequest) {
    demoLoginRequest = apiPost<void>("/api/demo/login", {}).catch((error) => {
      demoLoginRequest = null;
      throw error;
    });
  }
  return demoLoginRequest;
}

export default function PublicDemoEntry() {
  const [error, setError] = useState("");

  useEffect(() => {
    let active = true;

    startDemoSession()
      .then(() => {
        if (active) {
          window.location.replace("/");
        }
      })
      .catch((cause: unknown) => {
        if (active) {
          setError(
            cause instanceof Error
              ? cause.message
              : "The public demo is currently unavailable.",
          );
        }
      });

    return () => {
      active = false;
    };
  }, []);

  return (
    <>
      <PageMeta
        title="Opening Public Demo | CrickLocal"
        description="Opening the CrickLocal public demo workspace"
      />
      <main className="flex min-h-screen items-center justify-center bg-gray-50 px-4 dark:bg-gray-950">
        <div className="w-full max-w-md rounded-2xl border border-gray-200 bg-white p-8 text-center shadow-sm dark:border-gray-800 dark:bg-gray-900">
          {error ? (
            <>
              <h1 className="text-xl font-semibold text-gray-900 dark:text-white">
                Demo is unavailable
              </h1>
              <p role="alert" className="mt-3 text-sm text-error-600 dark:text-error-400">
                {error}
              </p>
              <Link
                to="/signin"
                className="mt-6 inline-flex rounded-lg bg-brand-600 px-5 py-3 text-sm font-medium text-white hover:bg-brand-700"
              >
                Back to sign in
              </Link>
            </>
          ) : (
            <>
              <div className="mx-auto mb-4 h-10 w-10 animate-spin rounded-full border-4 border-gray-200 border-t-brand-600" />
              <h1 className="text-xl font-semibold text-gray-900 dark:text-white">
                Opening CricketLocal Demo
              </h1>
              <p className="mt-2 text-sm text-gray-500 dark:text-gray-400">
                Preparing the shared demo workspace...
              </p>
            </>
          )}
        </div>
      </main>
    </>
  );
}

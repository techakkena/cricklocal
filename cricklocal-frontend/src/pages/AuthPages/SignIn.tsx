import { useState } from "react";
import PageMeta from "../../components/common/PageMeta";
import AuthLayout from "./AuthPageLayout";
import SignInForm from "../../components/auth/SignInForm";
import { apiPost } from "../../api/apiClient";

export default function SignIn() {
  const [startingDemo, setStartingDemo] = useState(false);
  const [demoError, setDemoError] = useState("");

  async function startDemo() {
    try {
      setStartingDemo(true);
      setDemoError("");
      await apiPost<void>("/api/demo/login", {});
      window.location.assign("/");
    } catch (error) {
      setDemoError(
        error instanceof Error
          ? error.message
          : "The public demo is currently unavailable.",
      );
    } finally {
      setStartingDemo(false);
    }
  }

  return (
    <>
      <PageMeta
        title="Sign In | CrickLocal"
        description="Sign in to CrickLocal"
      />
      <AuthLayout>
        <SignInForm />
        <div className="mt-6 border-t border-gray-200 pt-5 dark:border-gray-800">
          <div className="mb-3 text-center">
            <p className="text-sm font-semibold text-gray-800 dark:text-white/90">
              Explore CricketLocal
            </p>
            <p className="mt-1 text-xs text-gray-500 dark:text-gray-400">
              Try the sample Admin workspace. It is shared by demo visitors, but isolated from all real club workspaces. Do not enter real personal data.
            </p>
          </div>
          {demoError && (
            <p role="alert" className="mb-3 rounded-lg bg-error-50 px-3 py-2 text-sm text-error-600 dark:bg-error-500/10 dark:text-error-400">
              {demoError}
            </p>
          )}
          <button
            type="button"
            onClick={startDemo}
            disabled={startingDemo}
            className="w-full rounded-lg border border-brand-500 px-4 py-3 text-sm font-semibold text-brand-600 transition hover:bg-brand-50 disabled:cursor-not-allowed disabled:opacity-50 dark:text-brand-400 dark:hover:bg-brand-500/10"
          >
            {startingDemo ? "Opening demo workspace..." : "Try Public Demo"}
          </button>
        </div>
      </AuthLayout>
    </>
  );
}

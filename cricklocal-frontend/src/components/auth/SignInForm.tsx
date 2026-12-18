import { Link, useSearchParams } from "react-router";
import { API_BASE_URL } from "../../api/apiClient";

function GoogleMark() {
  return (
    <svg
      aria-hidden="true"
      width="20"
      height="20"
      viewBox="0 0 48 48"
      fill="none"
    >
      <path
        fill="#4285F4"
        d="M43.6 24.5c0-1.4-.1-2.8-.4-4.1H24v7.8h11A9.4 9.4 0 0 1 31 34.4v5.1h6.6c3.9-3.6 6-8.8 6-15Z"
      />
      <path
        fill="#34A853"
        d="M24 44c5.5 0 10.1-1.8 13.5-4.9L31 34c-1.8 1.2-4.1 1.9-7 1.9-5.3 0-9.8-3.6-11.4-8.4H5.8v5.3A20 20 0 0 0 24 44Z"
      />
      <path
        fill="#FBBC05"
        d="M12.6 27.5a12 12 0 0 1 0-7v-5.3H5.8a20 20 0 0 0 0 17.6l6.8-5.3Z"
      />
      <path
        fill="#EA4335"
        d="M24 12.1c3 0 5.7 1 7.8 3.1l5.9-5.9A19.7 19.7 0 0 0 24 4 20 20 0 0 0 5.8 15.2l6.8 5.3C14.2 15.7 18.7 12.1 24 12.1Z"
      />
    </svg>
  );
}

export default function SignInForm() {
  const [searchParams] = useSearchParams();
  const gmailOnlyError = searchParams.get("error") === "GMAIL_ONLY";

  const continueWithGoogle = () => {
    window.location.href = `${API_BASE_URL}/oauth2/authorization/google`;
  };

  return (
    <div className="flex w-full flex-1 flex-col">
      <div className="mx-auto w-full max-w-md pt-10">
        <Link
          to="/"
          className="inline-flex items-center text-sm text-gray-500 transition-colors hover:text-gray-700 dark:text-gray-400 dark:hover:text-gray-300"
        >
          Back to CricketLocal
        </Link>
      </div>

      <div className="mx-auto flex w-full max-w-md flex-1 flex-col justify-center">
        <div>
          <div className="mb-6">
            <h1 className="mb-2 text-title-sm font-semibold text-gray-800 dark:text-white/90 sm:text-title-md">
              Welcome to CricketLocal
            </h1>
            <p className="text-sm text-gray-500 dark:text-gray-400">
              Sign in securely using your Google account.
            </p>
          </div>

          {gmailOnlyError && (
            <div
              role="alert"
              className="mb-5 rounded-lg border border-amber-200 bg-amber-50 p-4 text-sm text-amber-800 dark:border-amber-900/40 dark:bg-amber-900/10 dark:text-amber-300"
            >
              New CricketLocal accounts can currently be created only with a
              verified @gmail.com address. Please choose a Gmail account.
            </div>
          )}

          <button
            type="button"
            onClick={continueWithGoogle}
            className="inline-flex w-full items-center justify-center gap-3 rounded-lg border border-gray-200 bg-white px-5 py-3 text-sm font-semibold text-gray-700 shadow-theme-xs transition hover:bg-gray-50 dark:border-gray-700 dark:bg-white/[0.04] dark:text-white/90 dark:hover:bg-white/[0.08]"
          >
            <GoogleMark />
            Continue with Google
          </button>

          <p className="mt-5 text-center text-sm text-gray-500 dark:text-gray-400">
            New to CricketLocal?{" "}
            <Link
              to="/signup"
              className="font-semibold text-brand-500 hover:text-brand-600 dark:text-brand-400"
            >
              Create an account
            </Link>
          </p>

          <div className="mt-6 rounded-lg bg-gray-50 p-4 text-xs leading-5 text-gray-500 dark:bg-white/[0.03] dark:text-gray-400">
            For now, new registrations use verified Gmail accounts only.
            Mobile-number sign-in and other email providers will be added later.
            Existing linked accounts can continue using Google sign-in.
          </div>
        </div>
      </div>
    </div>
  );
}

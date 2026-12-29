import { useMemo, useState } from "react";
import PageMeta from "../../components/common/PageMeta";

export default function PublicDemo() {
  const [copied, setCopied] = useState(false);
  const demoUrl = useMemo(() => `${window.location.origin}/demo`, []);

  async function copyDemoLink() {
    try {
      await navigator.clipboard.writeText(demoUrl);
      setCopied(true);
      window.setTimeout(() => setCopied(false), 2500);
    } catch {
      window.prompt("Copy the public demo link:", demoUrl);
    }
  }

  return (
    <>
      <PageMeta
        title="Public Demo | CrickLocal"
        description="Manage and share the CrickLocal public demo link"
      />
      <div className="mx-auto max-w-4xl space-y-6">
        <div>
          <h1 className="text-2xl font-semibold text-gray-900 dark:text-white">
            Public Demo
          </h1>
          <p className="mt-1 text-sm text-gray-500 dark:text-gray-400">
            Share a direct link for visitors to explore CrickLocal without adding a demo option to the sign-in page.
          </p>
        </div>

        <section className="rounded-2xl border border-gray-200 bg-white p-6 shadow-sm dark:border-gray-800 dark:bg-white/[0.03]">
          <div className="flex flex-col gap-4 sm:flex-row sm:items-center sm:justify-between">
            <div className="min-w-0 flex-1">
              <p className="text-sm font-medium text-gray-700 dark:text-gray-300">
                Public demo URL
              </p>
              <p className="mt-2 break-all rounded-lg bg-gray-50 px-4 py-3 text-sm text-brand-600 dark:bg-gray-900 dark:text-brand-400">
                {demoUrl}
              </p>
            </div>
            <button
              type="button"
              onClick={copyDemoLink}
              className="inline-flex shrink-0 items-center justify-center rounded-lg bg-brand-600 px-5 py-3 text-sm font-medium text-white transition hover:bg-brand-700"
            >
              {copied ? "Copied" : "Copy demo link"}
            </button>
          </div>
          <p className="mt-3 text-xs text-gray-500 dark:text-gray-400">
            Visitors can open this URL directly. The normal /signin page remains unchanged.
          </p>
        </section>

        <section className="rounded-2xl border border-amber-200 bg-amber-50 p-6 dark:border-amber-500/20 dark:bg-amber-500/5">
          <h2 className="text-base font-semibold text-amber-900 dark:text-amber-300">
            Live data access â€” read only
          </h2>
          <ul className="mt-3 list-disc space-y-2 pl-5 text-sm text-amber-900/90 dark:text-amber-200/90">
            <li>Visitors see the live cricket records in the configured Super Admin workspace. Changes made by the Super Admin appear in the demo automatically.</li>
            <li>Public demo sessions cannot create, edit, delete, upload, score, or otherwise change production records.</li>
            <li>User management, player-registration management, and User Permissions remain unavailable to demo visitors.</li>
            <li>Player phone numbers are hidden in demo responses. Do not add private information to public cricket records.</li>
          </ul>
        </section>
      </div>
    </>
  );
}

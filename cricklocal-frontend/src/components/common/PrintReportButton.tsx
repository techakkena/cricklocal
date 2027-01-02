import "./report-print.css";

interface PrintReportButtonProps {
  disabled?: boolean;
  onPrint?: () => void;
}

export default function PrintReportButton({
  disabled = false,
  onPrint,
}: PrintReportButtonProps) {
  return (
    <button
      type="button"
      disabled={disabled}
      onClick={() => {
        if (onPrint) {
          onPrint();
          return;
        }
        window.print();
      }}
      aria-label="Print or save this report as PDF"
      title="Open print options to print or save this report as a PDF"
      className="cricklocal-no-print inline-flex items-center gap-2 rounded-lg border border-brand-500 px-4 py-2 text-sm font-semibold text-brand-600 transition hover:bg-brand-50 disabled:cursor-not-allowed disabled:opacity-50 dark:text-brand-400 dark:hover:bg-brand-500/10"
    >
      <svg
        aria-hidden="true"
        viewBox="0 0 24 24"
        className="h-4 w-4"
        fill="none"
        stroke="currentColor"
        strokeWidth="1.8"
      >
        <path strokeLinecap="round" strokeLinejoin="round" d="M7 8V3h10v5M7 17H5a2 2 0 0 1-2-2v-5a2 2 0 0 1 2-2h14a2 2 0 0 1 2 2v5h-2M7 14h10v7H7z" />
        <path strokeLinecap="round" strokeLinejoin="round" d="M17 11h.01" />
      </svg>
      Print / Save PDF
    </button>
  );
}

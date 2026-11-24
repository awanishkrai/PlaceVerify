import React from 'react';
import { Verdict } from '@/lib/api';

interface VerdictBadgeProps {
  verdict: Verdict;
  className?: string;
}

export function VerdictBadge({ verdict, className = '' }: VerdictBadgeProps) {
  const styles: Record<Verdict, { bg: string; text: string; label: string }> = {
    VERIFIED: {
      bg: 'bg-emerald-100 dark:bg-emerald-950/60 text-emerald-800 dark:text-emerald-300 border-emerald-300 dark:border-emerald-700',
      text: 'Verified Drive',
      label: 'Officially Verified',
    },
    SCAM: {
      bg: 'bg-rose-100 dark:bg-rose-950/60 text-rose-800 dark:text-rose-300 border-rose-300 dark:border-rose-700',
      text: 'Flagged Scam',
      label: 'Likely Scam',
    },
    PENDING: {
      bg: 'bg-amber-100 dark:bg-amber-950/60 text-amber-800 dark:text-amber-300 border-amber-300 dark:border-amber-700',
      text: 'Needs Review',
      label: 'Unverified / In Queue',
    },
    UNKNOWN: {
      bg: 'bg-slate-100 dark:bg-slate-800 text-slate-700 dark:text-slate-300 border-slate-300 dark:border-slate-600',
      text: 'Unknown',
      label: 'Suspicious',
    },
  };

  const current = styles[verdict] ?? styles.UNKNOWN;

  return (
    <span
      className={`inline-flex items-center gap-1.5 px-2.5 py-1 rounded-full text-xs font-semibold border ${current.bg} ${className}`}
    >
      <span className="w-1.5 h-1.5 rounded-full bg-current opacity-80" />
      {current.label}
    </span>
  );
}


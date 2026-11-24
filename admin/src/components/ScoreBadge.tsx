import React from 'react';

interface ScoreBadgeProps {
  score: number;
  className?: string;
}

export function ScoreBadge({ score, className = '' }: ScoreBadgeProps) {
  let color = 'text-rose-600 bg-rose-50 border-rose-200 dark:bg-rose-950/40 dark:text-rose-400 dark:border-rose-800';
  if (score >= 70) {
    color = 'text-emerald-600 bg-emerald-50 border-emerald-200 dark:bg-emerald-950/40 dark:text-emerald-400 dark:border-emerald-800';
  } else if (score >= 40) {
    color = 'text-amber-600 bg-amber-50 border-amber-200 dark:bg-amber-950/40 dark:text-amber-400 dark:border-amber-800';
  }

  return (
    <div
      className={`inline-flex items-center gap-1 px-2.5 py-0.5 rounded-md border text-xs font-mono font-bold ${color} ${className}`}
    >
      <span>Score</span>
      <span>{score}/100</span>
    </div>
  );
}


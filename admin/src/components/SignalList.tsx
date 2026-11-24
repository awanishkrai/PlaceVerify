import React from 'react';
import { RuleSignal } from '@/lib/api';

interface SignalListProps {
  signals: RuleSignal[];
}

export function SignalList({ signals }: SignalListProps) {
  if (!signals || signals.length === 0) {
    return (
      <p className="text-xs text-slate-500 italic">No specific rule signals recorded.</p>
    );
  }

  return (
    <div className="space-y-2">
      {signals.map((sig, idx) => {
        const isNegative = sig.score_delta < 0;
        return (
          <div
            key={idx}
            className={`p-2.5 rounded-lg border text-xs flex items-start justify-between gap-3 ${
              isNegative
                ? 'bg-rose-50/50 border-rose-200 dark:bg-rose-950/20 dark:border-rose-900/50 text-rose-900 dark:text-rose-200'
                : 'bg-emerald-50/50 border-emerald-200 dark:bg-emerald-950/20 dark:border-emerald-900/50 text-emerald-900 dark:text-emerald-200'
            }`}
          >
            <div>
              <div className="font-semibold flex items-center gap-1.5">
                <span>{sig.name}</span>
                <span className="text-[10px] px-1.5 py-0.2 rounded bg-black/10 dark:bg-white/10 uppercase font-mono">
                  {sig.impact}
                </span>
              </div>
              <p className="mt-0.5 text-slate-600 dark:text-slate-300">{sig.description}</p>
            </div>
            <span
              className={`font-mono font-bold whitespace-nowrap ${
                isNegative ? 'text-rose-600 dark:text-rose-400' : 'text-emerald-600 dark:text-emerald-400'
              }`}
            >
              {sig.score_delta > 0 ? `+${sig.score_delta}` : sig.score_delta}
            </span>
          </div>
        );
      })}
    </div>
  );
}


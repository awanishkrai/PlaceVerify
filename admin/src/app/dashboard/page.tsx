'use client';

import React, { useEffect, useState } from 'react';
import Link from 'next/link';
import { useAuth } from '@/lib/auth-context';
import { fetchQueue, Post } from '@/lib/api';
import { VerdictBadge } from '@/components/VerdictBadge';
import { ScoreBadge } from '@/components/ScoreBadge';

export default function DashboardOverviewPage() {
  const { idToken } = useAuth();
  const [queue, setQueue] = useState<Post[]>([]);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    if (!idToken) return;
    fetchQueue(idToken)
      .then((res) => {
        setQueue(res.results ?? []);
      })
      .catch(() => {
        // Dev fallback if mock
      })
      .finally(() => setLoading(false));
  }, [idToken]);

  return (
    <div className="space-y-8">
      <div>
        <h1 className="text-2xl font-bold tracking-tight text-white">Placement Cell Moderator Overview</h1>
        <p className="text-sm text-slate-400 mt-1">
          Review forwarded messages flagged by the hybrid AI scorer and community reports.
        </p>
      </div>

      {/* Metrics Grid */}
      <div className="grid grid-cols-1 md:grid-cols-3 gap-5">
        <div className="p-5 rounded-2xl bg-slate-900 border border-slate-800">
          <div className="flex items-center justify-between">
            <span className="text-xs font-semibold text-slate-400 uppercase tracking-wider">Queue Pending</span>
            <span className="text-xl">🚨</span>
          </div>
          <p className="text-3xl font-extrabold text-amber-400 mt-3">{queue.length}</p>
          <span className="text-xs text-slate-500 mt-1 block">Requires manual review</span>
        </div>

        <div className="p-5 rounded-2xl bg-slate-900 border border-slate-800">
          <div className="flex items-center justify-between">
            <span className="text-xs font-semibold text-slate-400 uppercase tracking-wider">Scam Detection</span>
            <span className="text-xl">🛡️</span>
          </div>
          <p className="text-3xl font-extrabold text-emerald-400 mt-3">10 Rules</p>
          <span className="text-xs text-slate-500 mt-1 block">Deterministic + LLM Blend</span>
        </div>

        <div className="p-5 rounded-2xl bg-slate-900 border border-slate-800">
          <div className="flex items-center justify-between">
            <span className="text-xs font-semibold text-slate-400 uppercase tracking-wider">Known Recruiters</span>
            <span className="text-xl">🏢</span>
          </div>
          <p className="text-3xl font-extrabold text-blue-400 mt-3">40</p>
          <span className="text-xs text-slate-500 mt-1 block">Indian verified recruiters</span>
        </div>
      </div>

      {/* Flagged Queue Preview */}
      <div className="space-y-4">
        <div className="flex items-center justify-between">
          <h2 className="text-lg font-bold text-white">Pending Verification Queue</h2>
          <Link
            href="/dashboard/queue"
            className="text-xs font-semibold text-blue-400 hover:text-blue-300"
          >
            View Full Queue →
          </Link>
        </div>

        {loading ? (
          <div className="p-8 text-center text-slate-500 text-sm">Loading queue...</div>
        ) : queue.length === 0 ? (
          <div className="p-8 rounded-2xl bg-slate-900/50 border border-slate-800 text-center text-slate-400 text-sm">
            🎉 All posts are reviewed! No pending items in the verification queue.
          </div>
        ) : (
          <div className="space-y-3">
            {queue.slice(0, 5).map((post) => (
              <div
                key={post.id}
                className="p-4 rounded-xl bg-slate-900 border border-slate-800 flex items-center justify-between gap-4"
              >
                <div>
                  <div className="flex items-center gap-2">
                    <span className="font-bold text-white text-sm">
                      {post.extracted.company ?? 'Unknown Company'}
                    </span>
                    <VerdictBadge verdict={post.verdict} />
                    <ScoreBadge score={post.trust_score} />
                  </div>
                  <p className="text-xs text-slate-400 mt-1">
                    {post.extracted.role ?? 'Placement Notice'} · {post.extracted.deadline ?? 'No deadline'}
                  </p>
                </div>
                <Link
                  href={`/dashboard/queue/${post.id}`}
                  className="px-3 py-1.5 rounded-lg bg-blue-600 hover:bg-blue-700 text-xs font-semibold text-white transition whitespace-nowrap"
                >
                  Review Post
                </Link>
              </div>
            ))}
          </div>
        )}
      </div>
    </div>
  );
}


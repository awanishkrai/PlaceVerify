'use client';

import React, { useEffect, useState } from 'react';
import Link from 'next/link';
import { useAuth } from '@/lib/auth-context';
import { fetchQueue, Post } from '@/lib/api';
import { VerdictBadge } from '@/components/VerdictBadge';
import { ScoreBadge } from '@/components/ScoreBadge';

export default function QueueListPage() {
  const { idToken } = useAuth();
  const [posts, setPosts] = useState<Post[]>([]);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    if (!idToken) return;
    fetchQueue(idToken)
      .then((res) => setPosts(res.results ?? []))
      .catch(() => {})
      .finally(() => setLoading(false));
  }, [idToken]);

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-bold tracking-tight text-white">Flagged & Pending Review Queue</h1>
        <p className="text-sm text-slate-400 mt-1">
          Posts awaiting moderator confirmation before being marked Officially Verified or Scam.
        </p>
      </div>

      {loading ? (
        <div className="p-12 text-center text-slate-500 text-sm">Loading queue...</div>
      ) : posts.length === 0 ? (
        <div className="p-12 rounded-2xl bg-slate-900 border border-slate-800 text-center text-slate-400 text-sm">
          No unreviewed posts in the moderation queue.
        </div>
      ) : (
        <div className="grid grid-cols-1 gap-4">
          {posts.map((post) => (
            <div
              key={post.id}
              className="p-5 rounded-xl bg-slate-900 border border-slate-800 hover:border-slate-700 transition space-y-3"
            >
              <div className="flex flex-wrap items-center justify-between gap-3">
                <div className="flex items-center gap-3">
                  <span className="font-bold text-white text-base">
                    {post.extracted.company ?? 'Unknown Company'}
                  </span>
                  <VerdictBadge verdict={post.verdict} />
                  <ScoreBadge score={post.trust_score} />
                </div>
                <Link
                  href={`/dashboard/queue/${post.id}`}
                  className="px-4 py-2 rounded-lg bg-blue-600 hover:bg-blue-700 text-xs font-semibold text-white transition"
                >
                  Review Details →
                </Link>
              </div>

              <p className="text-xs text-slate-400">
                <span className="font-semibold text-slate-300">Role:</span> {post.extracted.role ?? 'General'} ·{' '}
                <span className="font-semibold text-slate-300">Type:</span> {post.extracted.employment_type ?? 'Drive'} ·{' '}
                <span className="font-semibold text-slate-300">Package:</span> {post.extracted.stipend ?? 'Not disclosed'}
              </p>

              <p className="text-xs font-mono text-slate-500 bg-slate-950 p-2.5 rounded-lg line-clamp-2">
                {post.raw_text}
              </p>

              <div className="flex items-center gap-4 text-xs text-slate-500 pt-2 border-t border-slate-800">
                <span>Submitted: {new Date(post.submitted_at).toLocaleDateString()}</span>
                <span>Community votes: 👍 {post.upvote_count} · 👎 {post.downvote_count}</span>
              </div>
            </div>
          ))}
        </div>
      )}
    </div>
  );
}


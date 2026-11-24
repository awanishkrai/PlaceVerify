'use client';

import React, { useEffect, useState } from 'react';
import Link from 'next/link';
import { useAuth } from '@/lib/auth-context';
import { fetchPosts, Post, Verdict } from '@/lib/api';
import { VerdictBadge } from '@/components/VerdictBadge';
import { ScoreBadge } from '@/components/ScoreBadge';

export default function FeedPage() {
  const { idToken } = useAuth();
  const [posts, setPosts] = useState<Post[]>([]);
  const [loading, setLoading] = useState(true);
  const [search, setSearch] = useState('');
  const [verdictFilter, setVerdictFilter] = useState<Verdict | ''>('');

  useEffect(() => {
    if (!idToken) return;
    setLoading(true);
    fetchPosts(idToken, { search: search || undefined, verdict: verdictFilter || undefined })
      .then((res) => setPosts(res.results ?? []))
      .catch(() => {})
      .finally(() => setLoading(false));
  }, [idToken, search, verdictFilter]);

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-bold tracking-tight text-white">All Campus Postings Feed</h1>
        <p className="text-sm text-slate-400 mt-1">
          Full catalog of analyzed campus drives, verified notices, and scam alerts.
        </p>
      </div>

      {/* Filter and Search Bar */}
      <div className="flex flex-wrap gap-3">
        <input
          type="text"
          value={search}
          onChange={(e) => setSearch(e.target.value)}
          placeholder="Search by company or role..."
          className="flex-1 min-w-[240px] px-3.5 py-2 text-xs rounded-xl bg-slate-900 border border-slate-800 text-white placeholder-slate-500 focus:outline-none focus:border-blue-500"
        />

        <select
          value={verdictFilter}
          onChange={(e) => setVerdictFilter(e.target.value as Verdict | '')}
          className="px-3.5 py-2 text-xs rounded-xl bg-slate-900 border border-slate-800 text-white focus:outline-none focus:border-blue-500"
        >
          <option value="">All Verdicts</option>
          <option value="VERIFIED">Verified</option>
          <option value="SCAM">Scam</option>
          <option value="PENDING">Pending Review</option>
        </select>
      </div>

      {loading ? (
        <div className="p-12 text-center text-slate-500 text-sm">Loading posts...</div>
      ) : posts.length === 0 ? (
        <div className="p-12 rounded-2xl bg-slate-900 border border-slate-800 text-center text-slate-400 text-sm">
          No posts matching current filters.
        </div>
      ) : (
        <div className="grid grid-cols-1 gap-3">
          {posts.map((post) => (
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
                  {post.extracted.role ?? 'Notice'} · {post.extracted.deadline ?? 'No deadline'} · CTC: {post.extracted.stipend ?? 'N/A'}
                </p>
              </div>
              <Link
                href={`/dashboard/queue/${post.id}`}
                className="px-3 py-1.5 rounded-lg border border-slate-700 hover:bg-slate-800 text-xs font-semibold text-slate-200 transition whitespace-nowrap"
              >
                Inspect
              </Link>
            </div>
          ))}
        </div>
      )}
    </div>
  );
}


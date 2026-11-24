'use client';

import React, { useState } from 'react';
import { Post, ExtractedDetails } from '@/lib/api';
import { VerdictBadge } from './VerdictBadge';
import { ScoreBadge } from './ScoreBadge';
import { SignalList } from './SignalList';
import { EditPostModal } from './EditPostModal';

interface PostDetailCardProps {
  post: Post;
  onVerify: (id: string, note?: string) => Promise<void>;
  onMarkScam: (id: string, note?: string) => Promise<void>;
  onEdit: (id: string, updated: Partial<ExtractedDetails>) => Promise<void>;
}

export function PostDetailCard({ post, onVerify, onMarkScam, onEdit }: PostDetailCardProps) {
  const [showEdit, setShowEdit] = useState(false);
  const [note, setNote] = useState('');
  const [submitting, setSubmitting] = useState(false);

  async function handleAction(action: 'verify' | 'scam') {
    setSubmitting(true);
    try {
      if (action === 'verify') {
        await onVerify(post.id, note);
      } else {
        await onMarkScam(post.id, note);
      }
      setNote('');
    } catch (err) {
      alert((err as Error).message);
    } finally {
      setSubmitting(false);
    }
  }

  const { extracted } = post;

  return (
    <div className="bg-white dark:bg-slate-900 rounded-xl border border-slate-200 dark:border-slate-800 shadow-sm p-6 space-y-6">
      {/* Header */}
      <div className="flex flex-wrap items-start justify-between gap-4 pb-4 border-b border-slate-200 dark:border-slate-800">
        <div>
          <div className="flex items-center gap-3">
            <h2 className="text-xl font-bold text-slate-900 dark:text-white">
              {extracted.company ?? 'Unknown Company'}
            </h2>
            <VerdictBadge verdict={post.verdict} />
            <ScoreBadge score={post.trust_score} />
          </div>
          <p className="text-sm text-slate-600 dark:text-slate-400 mt-1">
            {extracted.role ?? 'Placement Notice'} · {extracted.employment_type ?? 'Drive'}
          </p>
        </div>

        <button
          onClick={() => setShowEdit(true)}
          className="px-3 py-1.5 text-xs font-semibold rounded-lg border border-slate-300 dark:border-slate-700 hover:bg-slate-50 dark:hover:bg-slate-800"
        >
          Edit Fields
        </button>
      </div>

      {/* Grid of details */}
      <div className="grid grid-cols-2 md:grid-cols-4 gap-4 text-xs">
        <div className="p-3 rounded-lg bg-slate-50 dark:bg-slate-800/50">
          <span className="text-slate-500 block">Deadline</span>
          <span className="font-semibold text-slate-900 dark:text-white mt-0.5 block">
            {extracted.deadline ?? 'Not specified'}
          </span>
        </div>
        <div className="p-3 rounded-lg bg-slate-50 dark:bg-slate-800/50">
          <span className="text-slate-500 block">Min CGPA</span>
          <span className="font-semibold text-slate-900 dark:text-white mt-0.5 block">
            {extracted.cgpa_cutoff ? `${extracted.cgpa_cutoff} CGPA` : 'Any'}
          </span>
        </div>
        <div className="p-3 rounded-lg bg-slate-50 dark:bg-slate-800/50">
          <span className="text-slate-500 block">Compensation</span>
          <span className="font-semibold text-slate-900 dark:text-white mt-0.5 block">
            {extracted.stipend ?? 'Not disclosed'}
          </span>
        </div>
        <div className="p-3 rounded-lg bg-slate-50 dark:bg-slate-800/50">
          <span className="text-slate-500 block">Community Votes</span>
          <span className="font-semibold text-slate-900 dark:text-white mt-0.5 block">
            👍 {post.upvote_count} · 👎 {post.downvote_count}
          </span>
        </div>
      </div>

      {/* Official Link */}
      {extracted.apply_link && (
        <div className="p-3 rounded-lg border border-blue-200 bg-blue-50/50 dark:bg-blue-950/20 dark:border-blue-900 text-xs flex items-center justify-between">
          <div className="truncate mr-4">
            <span className="font-semibold text-blue-900 dark:text-blue-300 mr-2">Apply URL:</span>
            <span className="text-blue-700 dark:text-blue-400 font-mono">{extracted.apply_link}</span>
          </div>
          <a
            href={extracted.apply_link}
            target="_blank"
            rel="noopener noreferrer"
            className="text-blue-600 hover:underline font-semibold whitespace-nowrap"
          >
            Open ↗
          </a>
        </div>
      )}

      {/* Signals Accordion/List */}
      <div>
        <h4 className="text-xs font-bold uppercase tracking-wider text-slate-500 mb-2">
          Rule Engine Signals
        </h4>
        <SignalList signals={post.signals} />
      </div>

      {/* Raw Submitted Text */}
      <div>
        <h4 className="text-xs font-bold uppercase tracking-wider text-slate-500 mb-2">
          Submitted Raw Text (PII Scrubbed)
        </h4>
        <pre className="p-3 rounded-lg bg-slate-900 text-slate-200 text-xs font-mono whitespace-pre-wrap max-h-48 overflow-y-auto">
          {post.raw_text}
        </pre>
      </div>

      {/* Moderation Controls */}
      <div className="pt-4 border-t border-slate-200 dark:border-slate-800 space-y-3">
        <label className="block text-xs font-medium text-slate-700 dark:text-slate-300">
          Moderator Audit Note
        </label>
        <input
          type="text"
          value={note}
          onChange={(e) => setNote(e.target.value)}
          placeholder="e.g. Cross-checked with placement coordinator, verified real."
          className="w-full px-3 py-2 text-xs rounded-lg border border-slate-300 dark:border-slate-700 bg-white dark:bg-slate-800"
        />

        <div className="flex gap-3">
          <button
            onClick={() => handleAction('verify')}
            disabled={submitting}
            className="flex-1 py-2.5 px-4 rounded-lg bg-emerald-600 hover:bg-emerald-700 text-white font-semibold text-xs transition disabled:opacity-50"
          >
            Mark Officially Verified
          </button>
          <button
            onClick={() => handleAction('scam')}
            disabled={submitting}
            className="flex-1 py-2.5 px-4 rounded-lg bg-rose-600 hover:bg-rose-700 text-white font-semibold text-xs transition disabled:opacity-50"
          >
            Mark Confirmed Scam
          </button>
        </div>
      </div>

      <EditPostModal
        initial={extracted}
        isOpen={showEdit}
        onClose={() => setShowEdit(false)}
        onSave={async (updated) => {
          await onEdit(post.id, updated);
        }}
      />
    </div>
  );
}


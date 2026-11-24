'use client';

import React, { useEffect, useState } from 'react';
import { useAuth } from '@/lib/auth-context';
import { fetchAuditLog, AuditLog } from '@/lib/api';

export default function AuditLogPage() {
  const { idToken } = useAuth();
  const [logs, setLogs] = useState<AuditLog[]>([]);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    if (!idToken) return;
    fetchAuditLog(idToken)
      .then((res) => setLogs(res.results ?? []))
      .catch(() => {})
      .finally(() => setLoading(false));
  }, [idToken]);

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-bold tracking-tight text-white">Moderation Audit Trail</h1>
        <p className="text-sm text-slate-400 mt-1">
          Immutable log of all verifications, scam flags, and manual overrides made by placement cell moderators.
        </p>
      </div>

      {loading ? (
        <div className="p-12 text-center text-slate-500 text-sm">Loading audit logs...</div>
      ) : logs.length === 0 ? (
        <div className="p-12 rounded-2xl bg-slate-900 border border-slate-800 text-center text-slate-400 text-sm">
          No moderation actions recorded yet.
        </div>
      ) : (
        <div className="rounded-2xl bg-slate-900 border border-slate-800 overflow-hidden">
          <table className="w-full text-left text-xs text-slate-300">
            <thead className="bg-slate-950 text-slate-400 uppercase tracking-wider font-mono border-b border-slate-800">
              <tr>
                <th className="py-3 px-4">Timestamp</th>
                <th className="py-3 px-4">Moderator</th>
                <th className="py-3 px-4">Action</th>
                <th className="py-3 px-4">Drive</th>
                <th className="py-3 px-4">Audit Note</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-800">
              {logs.map((log) => (
                <tr key={log.id} className="hover:bg-slate-800/40">
                  <td className="py-3 px-4 text-slate-400 whitespace-nowrap font-mono">
                    {new Date(log.timestamp).toLocaleString()}
                  </td>
                  <td className="py-3 px-4 font-semibold text-white">{log.moderator_email}</td>
                  <td className="py-3 px-4">
                    <span
                      className={`px-2 py-0.5 rounded text-[10px] font-bold font-mono ${
                        log.action === 'VERIFY'
                          ? 'bg-emerald-950 text-emerald-400 border border-emerald-800'
                          : log.action === 'SCAM'
                          ? 'bg-rose-950 text-rose-400 border border-rose-800'
                          : 'bg-blue-950 text-blue-400 border border-blue-800'
                      }`}
                    >
                      {log.action}
                    </span>
                  </td>
                  <td className="py-3 px-4">{log.post_company ?? 'Post ' + log.post_id}</td>
                  <td className="py-3 px-4 text-slate-400 italic">{log.note ?? '—'}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </div>
  );
}


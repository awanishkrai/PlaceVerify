'use client';

import React, { useEffect, useState } from 'react';
import { useAuth } from '@/lib/auth-context';
import { fetchCompanies, addCompany, KnownCompany } from '@/lib/api';

export default function CompaniesPage() {
  const { idToken } = useAuth();
  const [companies, setCompanies] = useState<KnownCompany[]>([]);
  const [loading, setLoading] = useState(true);

  // Form State
  const [name, setName] = useState('');
  const [domains, setDomains] = useState('');
  const [aliases, setAliases] = useState('');
  const [submitting, setSubmitting] = useState(false);

  useEffect(() => {
    if (!idToken) return;
    loadCompanies();
  }, [idToken]);

  function loadCompanies() {
    if (!idToken) return;
    setLoading(true);
    fetchCompanies(idToken)
      .then((res) => setCompanies(res.results ?? []))
      .catch(() => {})
      .finally(() => setLoading(false));
  }

  async function handleAddCompany(e: React.FormEvent) {
    e.preventDefault();
    if (!idToken || !name.trim()) return;

    setSubmitting(true);
    try {
      await addCompany(idToken, {
        name: name.trim(),
        official_domains: domains.split(',').map((d) => d.trim()).filter(Boolean),
        aliases: aliases.split(',').map((a) => a.trim()).filter(Boolean),
      });
      setName('');
      setDomains('');
      setAliases('');
      loadCompanies();
      alert('Company added to official database!');
    } catch (err) {
      alert((err as Error).message);
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <div className="space-y-8">
      <div>
        <h1 className="text-2xl font-bold tracking-tight text-white">Known Indian Recruiters & Domains</h1>
        <p className="text-sm text-slate-400 mt-1">
          Maintain verified official email and website domains used by the rule engine to catch typosquatting.
        </p>
      </div>

      {/* Add Company Card */}
      <div className="p-6 rounded-2xl bg-slate-900 border border-slate-800">
        <h3 className="text-sm font-bold text-white mb-4">Add Verified Recruiter Domain</h3>
        <form onSubmit={handleAddCompany} className="grid grid-cols-1 md:grid-cols-3 gap-4">
          <div>
            <label className="block text-xs font-medium text-slate-400 mb-1">Company Name</label>
            <input
              type="text"
              value={name}
              onChange={(e) => setName(e.target.value)}
              placeholder="e.g. Tata Consultancy Services"
              required
              className="w-full px-3 py-2 text-xs rounded-xl bg-slate-800 border border-slate-700 text-white"
            />
          </div>

          <div>
            <label className="block text-xs font-medium text-slate-400 mb-1">
              Official Domains (comma separated)
            </label>
            <input
              type="text"
              value={domains}
              onChange={(e) => setDomains(e.target.value)}
              placeholder="tcs.com, tata.com"
              required
              className="w-full px-3 py-2 text-xs rounded-xl bg-slate-800 border border-slate-700 text-white"
            />
          </div>

          <div>
            <label className="block text-xs font-medium text-slate-400 mb-1">
              Aliases (comma separated)
            </label>
            <input
              type="text"
              value={aliases}
              onChange={(e) => setAliases(e.target.value)}
              placeholder="TCS, Tata"
              className="w-full px-3 py-2 text-xs rounded-xl bg-slate-800 border border-slate-700 text-white"
            />
          </div>

          <div className="md:col-span-3 flex justify-end">
            <button
              type="submit"
              disabled={submitting}
              className="px-5 py-2 rounded-xl bg-blue-600 hover:bg-blue-700 text-white text-xs font-semibold transition disabled:opacity-50"
            >
              {submitting ? 'Saving...' : 'Add Verified Company'}
            </button>
          </div>
        </form>
      </div>

      {/* Companies List */}
      <div className="space-y-3">
        <h3 className="text-sm font-bold text-white">Active Verified Recruiters ({companies.length})</h3>
        {loading ? (
          <div className="p-8 text-center text-slate-500 text-sm">Loading recruiters...</div>
        ) : companies.length === 0 ? (
          <div className="p-8 rounded-xl bg-slate-900 border border-slate-800 text-center text-slate-500 text-sm">
            No known companies found in database. Seed data includes 40 Indian recruiters.
          </div>
        ) : (
          <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
            {companies.map((c) => (
              <div
                key={c.id}
                className="p-4 rounded-xl bg-slate-900 border border-slate-800 flex flex-col justify-between"
              >
                <div>
                  <h4 className="font-bold text-white text-sm">{c.name}</h4>
                  <div className="flex flex-wrap gap-1.5 mt-2">
                    {c.official_domains.map((d, i) => (
                      <span
                        key={i}
                        className="px-2 py-0.5 rounded-md bg-blue-950/60 border border-blue-800 text-blue-300 text-[11px] font-mono"
                      >
                        {d}
                      </span>
                    ))}
                  </div>
                </div>
                {c.aliases && c.aliases.length > 0 && (
                  <span className="text-[11px] text-slate-500 mt-2 block">
                    Aliases: {c.aliases.join(', ')}
                  </span>
                )}
              </div>
            ))}
          </div>
        )}
      </div>
    </div>
  );
}


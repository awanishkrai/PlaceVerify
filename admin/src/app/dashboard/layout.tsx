'use client';

import React, { useEffect } from 'react';
import Link from 'next/link';
import { usePathname, useRouter } from 'next/navigation';
import { useAuth } from '@/lib/auth-context';

export default function DashboardLayout({ children }: { children: React.ReactNode }) {
  const pathname = usePathname();
  const router = useRouter();
  const { currentUser, loading, signOut } = useAuth();

  useEffect(() => {
    if (!loading && !currentUser) {
      router.replace('/login');
    }
  }, [loading, currentUser, router]);

  if (loading || !currentUser) {
    return (
      <div className="min-h-screen flex items-center justify-center bg-slate-950 text-slate-400">
        Loading Moderator Console...
      </div>
    );
  }

  const navLinks = [
    { label: 'Overview', href: '/dashboard', icon: '📊' },
    { label: 'Flagged Queue', href: '/dashboard/queue', icon: '🚨' },
    { label: 'All Postings', href: '/dashboard/feed', icon: '📋' },
    { label: 'Known Companies', href: '/dashboard/companies', icon: '🏢' },
    { label: 'Audit Log', href: '/dashboard/audit', icon: '📜' },
  ];

  return (
    <div className="min-h-screen flex bg-slate-950 text-slate-100">
      {/* Sidebar */}
      <aside className="w-64 border-r border-slate-800 bg-slate-900/60 p-5 flex flex-col justify-between">
        <div>
          <div className="flex items-center gap-3 mb-8 px-2">
            <div className="w-9 h-9 rounded-xl bg-blue-600 flex items-center justify-center font-bold text-white shadow-lg shadow-blue-500/20">
              PV
            </div>
            <div>
              <span className="font-bold text-sm block">PlaceVerify</span>
              <span className="text-[11px] text-slate-400 block">Placement Cell Admin</span>
            </div>
          </div>

          <nav className="space-y-1">
            {navLinks.map((link) => {
              const isActive = pathname === link.href;
              return (
                <Link
                  key={link.href}
                  href={link.href}
                  className={`flex items-center gap-3 px-3 py-2.5 rounded-xl text-xs font-semibold transition ${
                    isActive
                      ? 'bg-blue-600 text-white shadow-sm'
                      : 'text-slate-400 hover:text-slate-200 hover:bg-slate-800/60'
                  }`}
                >
                  <span>{link.icon}</span>
                  <span>{link.label}</span>
                </Link>
              );
            })}
          </nav>
        </div>

        {/* User Info & Logout */}
        <div className="pt-4 border-t border-slate-800">
          <div className="px-2 mb-3">
            <span className="text-xs font-semibold block text-slate-200 truncate">
              {currentUser.email}
            </span>
            <span className="text-[10px] text-emerald-400 block font-mono">
              Authorized Moderator
            </span>
          </div>
          <button
            onClick={() => signOut()}
            className="w-full py-2 px-3 rounded-lg text-xs font-medium text-rose-400 hover:bg-rose-950/30 transition text-left flex items-center gap-2"
          >
            <span>🚪</span>
            <span>Sign Out</span>
          </button>
        </div>
      </aside>

      {/* Main Content */}
      <main className="flex-1 overflow-y-auto p-8 max-w-7xl mx-auto">{children}</main>
    </div>
  );
}


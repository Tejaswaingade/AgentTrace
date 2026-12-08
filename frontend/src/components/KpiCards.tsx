import React from 'react';
import { ShieldCheck, AlertOctagon, CheckCircle2, Activity, ArrowUpRight, Sparkles } from 'lucide-react';
import { AuditRecordSummary } from '../types/audit';
import { TiltCard } from './TiltCard';

export type KpiFilter = 'ALL' | 'APPROVED' | 'WARNING' | 'CRITICAL' | 'RISKS';

interface KpiCardsProps {
  audits: AuditRecordSummary[];
  activeFilter: KpiFilter;
  onFilterSelect: (filter: KpiFilter) => void;
}

export const KpiCards: React.FC<KpiCardsProps> = ({
  audits,
  activeFilter,
  onFilterSelect,
}) => {
  const totalAudits = audits.length;

  const auditsWithScore = audits.filter((a) => a.intentMatchScore !== null);
  const avgScore =
    auditsWithScore.length > 0
      ? Math.round(
          auditsWithScore.reduce((acc, a) => acc + (a.intentMatchScore || 0), 0) /
            auditsWithScore.length
        )
      : 0;

  const totalFlaggedRisks = audits.reduce((acc, a) => acc + (a.flaggedRisksCount || 0), 0);

  const approvedAudits = audits.filter(
    (a) => (a.intentMatchScore || 0) >= 70 && a.status === 'COMPLETED'
  ).length;

  const approvalRate =
    totalAudits > 0 ? Math.round((approvedAudits / totalAudits) * 100) : 0;

  const hasScoredAudits = auditsWithScore.length > 0;

  const handleCardClick = (filter: KpiFilter) => {
    const nextFilter = filter !== 'ALL' && activeFilter === filter ? 'ALL' : filter;
    onFilterSelect(nextFilter);
  };

  return (
    <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-5 mb-8 w-full">
      {/* 1. PR Gate Approval Rate (Mint Emerald Accent) */}
      <TiltCard
        onClick={() => handleCardClick('APPROVED')}
        glowColor="rgba(16, 185, 129, 0.22)"
        className={`p-5 sm:p-6 bg-white/95 dark:bg-slate-900/90 border rounded-2xl shadow-sm hover:border-emerald-500/40 relative overflow-hidden ${
          activeFilter === 'APPROVED'
            ? 'border-emerald-500 ring-2 ring-emerald-500/30'
            : 'border-slate-200/90 dark:border-slate-800/90'
        }`}
      >
        <div className="flex items-center justify-between mb-3.5">
          <span className="text-xs font-bold text-slate-500 dark:text-slate-400 uppercase tracking-wider">
            Gate Approval Rate
          </span>
          <div className="p-2 rounded-xl bg-emerald-500/10 text-emerald-600 dark:text-emerald-400 border border-emerald-500/20 shadow-sm">
            <CheckCircle2 className="w-4 h-4" />
          </div>
        </div>
        <div className="flex items-baseline gap-2">
          <span className="text-3xl font-black text-slate-900 dark:text-white tracking-tight font-mono">
            {approvalRate}%
          </span>
          <span className="inline-flex items-center gap-0.5 text-xs font-bold text-emerald-700 dark:text-emerald-400 bg-emerald-500/10 px-2 py-0.5 rounded-full border border-emerald-500/20">
            <ArrowUpRight className="w-3 h-3" />
            {approvedAudits}/{totalAudits} passed
          </span>
        </div>
        <div className="mt-4 h-1.5 w-full bg-slate-100 dark:bg-slate-800 rounded-full overflow-hidden">
          <div
            className="h-full bg-gradient-to-r from-emerald-500 via-teal-400 to-cyan-400 rounded-full transition-all duration-700 shadow-sm"
            style={{ width: `${approvalRate}%` }}
          ></div>
        </div>
      </TiltCard>

      {/* 2. Avg Intent Match Score (Arctic Cyan / Seafoam Accent) */}
      <TiltCard
        onClick={() => handleCardClick('WARNING')}
        glowColor="rgba(6, 182, 212, 0.22)"
        className={`p-5 sm:p-6 bg-white/95 dark:bg-slate-900/90 border rounded-2xl shadow-sm hover:border-cyan-500/40 relative overflow-hidden ${
          activeFilter === 'WARNING'
            ? 'border-cyan-500 ring-2 ring-cyan-500/30'
            : 'border-slate-200/90 dark:border-slate-800/90'
        }`}
      >
        <div className="flex items-center justify-between mb-3.5">
          <span className="text-xs font-bold text-slate-500 dark:text-slate-400 uppercase tracking-wider">
            Avg Intent Score
          </span>
          <div className="p-2 rounded-xl bg-cyan-500/10 text-cyan-600 dark:text-cyan-400 border border-cyan-500/20 shadow-sm">
            <ShieldCheck className="w-4 h-4" />
          </div>
        </div>
        <div className="flex items-baseline gap-2">
          <span className="text-3xl font-black text-slate-900 dark:text-white tracking-tight font-mono">
            {avgScore}%
          </span>
          <span
            className={`text-xs font-bold px-2.5 py-0.5 rounded-full border ${
              !hasScoredAudits
                ? 'bg-slate-100 dark:bg-slate-800 text-slate-600 dark:text-slate-400 border-slate-200 dark:border-slate-700'
                : avgScore >= 80
                ? 'bg-emerald-500/10 text-emerald-700 dark:text-emerald-400 border-emerald-500/20'
                : avgScore >= 60
                ? 'bg-amber-500/10 text-amber-700 dark:text-amber-400 border-amber-500/20'
                : 'bg-rose-500/10 text-rose-700 dark:text-rose-400 border-rose-500/20'
            }`}
          >
            {!hasScoredAudits ? 'No Data' : avgScore >= 80 ? 'Verified' : avgScore >= 60 ? 'Scope Drift' : 'Blocked'}
          </span>
        </div>
        <div className="mt-4 h-1.5 w-full bg-slate-100 dark:bg-slate-800 rounded-full overflow-hidden">
          <div
            className={`h-full rounded-full transition-all duration-700 ${
              !hasScoredAudits
                ? 'bg-slate-300 dark:bg-slate-700'
                : avgScore >= 80
                ? 'bg-gradient-to-r from-emerald-500 to-cyan-400'
                : avgScore >= 60
                ? 'bg-gradient-to-r from-amber-500 to-yellow-400'
                : 'bg-gradient-to-r from-rose-500 to-red-400'
            }`}
            style={{ width: `${hasScoredAudits ? avgScore : 0}%` }}
          ></div>
        </div>
      </TiltCard>

      {/* 3. Flagged Integrity Risks (Soft Coral / Rose Accent) */}
      <TiltCard
        onClick={() => handleCardClick('RISKS')}
        glowColor="rgba(244, 63, 94, 0.22)"
        className={`p-5 sm:p-6 bg-white/95 dark:bg-slate-900/90 border rounded-2xl shadow-sm hover:border-rose-500/40 relative overflow-hidden ${
          activeFilter === 'RISKS'
            ? 'border-rose-500 ring-2 ring-rose-500/30'
            : 'border-slate-200/90 dark:border-slate-800/90'
        }`}
      >
        <div className="flex items-center justify-between mb-3.5">
          <span className="text-xs font-bold text-slate-500 dark:text-slate-400 uppercase tracking-wider">
            Integrity Risks
          </span>
          <div className="p-2 rounded-xl bg-rose-500/10 text-rose-600 dark:text-rose-400 border border-rose-500/20 shadow-sm">
            <AlertOctagon className="w-4 h-4" />
          </div>
        </div>
        <div className="flex items-baseline gap-2">
          <span className="text-3xl font-black text-slate-900 dark:text-white tracking-tight font-mono">
            {totalFlaggedRisks}
          </span>
          <span className="text-xs font-semibold text-slate-500 dark:text-slate-400">
            Regressions intercepted
          </span>
        </div>
        <div className="mt-4 h-1.5 w-full bg-slate-100 dark:bg-slate-800 rounded-full overflow-hidden">
          <div
            className="h-full bg-gradient-to-r from-rose-500 to-amber-500 rounded-full transition-all duration-500"
            style={{ width: `${totalFlaggedRisks > 0 ? Math.min(100, Math.max(8, totalFlaggedRisks * 20)) : 0}%` }}
          ></div>
        </div>
      </TiltCard>

      {/* 4. Total PRs Audited (Warm Amber / Tangerine Accent) */}
      <TiltCard
        onClick={() => handleCardClick('ALL')}
        glowColor="rgba(245, 158, 11, 0.22)"
        className={`p-5 sm:p-6 bg-white/95 dark:bg-slate-900/90 border rounded-2xl shadow-sm hover:border-amber-500/40 relative overflow-hidden ${
          activeFilter === 'ALL'
            ? 'border-amber-500/50'
            : 'border-slate-200/90 dark:border-slate-800/90'
        }`}
      >
        <div className="flex items-center justify-between mb-3.5">
          <span className="text-xs font-bold text-slate-500 dark:text-slate-400 uppercase tracking-wider">
            PRs Audited
          </span>
          <div className="p-2 rounded-xl bg-amber-500/10 text-amber-600 dark:text-amber-400 border border-amber-500/20 shadow-sm">
            <Activity className="w-4 h-4" />
          </div>
        </div>
        <div className="flex items-baseline gap-2">
          <span className="text-3xl font-black text-slate-900 dark:text-white tracking-tight font-mono">
            {totalAudits}
          </span>
          <span className="text-xs font-bold text-emerald-600 dark:text-emerald-400 flex items-center gap-1">
            <Sparkles className="w-3 h-3" /> Real-time AST
          </span>
        </div>
        <div className="mt-4 h-1.5 w-full bg-slate-100 dark:bg-slate-800 rounded-full overflow-hidden">
          <div
            className="h-full bg-gradient-to-r from-amber-500 via-orange-400 to-emerald-400 rounded-full transition-all duration-500"
            style={{ width: `${totalAudits > 0 ? Math.min(100, Math.max(10, totalAudits * 10)) : 0}%` }}
          ></div>
        </div>
      </TiltCard>
    </div>
  );
};

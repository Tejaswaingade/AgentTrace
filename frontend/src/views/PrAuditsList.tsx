import React, { useState } from 'react';
import {
  GitPullRequest,
  GitCommit,
  AlertTriangle,
  CheckCircle2,
  Clock,
  ChevronRight,
  ChevronLeft,
  Search,
  Copy,
  Check,
  Sparkles,
  Zap,
} from 'lucide-react';
import confetti from 'canvas-confetti';
import { AuditRecordSummary, AuditStatus } from '../types/audit';
import type { KpiFilter } from '../components/KpiCards';

interface PrAuditsListProps {
  audits: AuditRecordSummary[];
  totalElements: number;
  totalPages: number;
  currentPage: number;
  onPageChange: (page: number) => void;
  onSelectAudit: (audit: AuditRecordSummary) => void;
  isLoading: boolean;
  onSeedDemo?: () => void;
  statusFilter: KpiFilter;
  onStatusFilterChange: (filter: KpiFilter) => void;
}

export const PrAuditsList: React.FC<PrAuditsListProps> = ({
  audits,
  totalElements,
  totalPages,
  currentPage,
  onPageChange,
  onSelectAudit,
  isLoading,
  onSeedDemo,
  statusFilter,
  onStatusFilterChange,
}) => {
  const [searchTerm, setSearchTerm] = useState('');
  const [copiedSha, setCopiedSha] = useState<string | null>(null);

  const copySha = (sha: string, e: React.MouseEvent) => {
    e.stopPropagation();
    navigator.clipboard.writeText(sha);
    setCopiedSha(sha);
    setTimeout(() => setCopiedSha(null), 2000);
  };

  const filteredAudits = audits.filter((a) => {
    const matchesSearch =
      a.prTitle.toLowerCase().includes(searchTerm.toLowerCase()) ||
      a.repositoryName.toLowerCase().includes(searchTerm.toLowerCase()) ||
      a.pullRequestNumber.toString().includes(searchTerm);

    if (!matchesSearch) return false;

    if (statusFilter === 'APPROVED') {
      return (a.intentMatchScore ?? 0) >= 85 && a.flaggedRisksCount === 0;
    }
    if (statusFilter === 'WARNING') {
      return (a.intentMatchScore ?? 0) >= 60 && (a.intentMatchScore ?? 0) < 85;
    }
    if (statusFilter === 'CRITICAL') {
      return (a.intentMatchScore ?? 0) < 60 || a.flaggedRisksCount >= 2;
    }
    if (statusFilter === 'RISKS') {
      return (a.flaggedRisksCount ?? 0) > 0;
    }

    return true;
  });

  const renderIntentMatchScore = (score: number | null, flaggedRisks: number) => {
    if (score === null) {
      return (
        <span className="text-xs text-slate-400 italic font-mono flex items-center gap-1">
          <Clock className="w-3 h-3 animate-spin text-teal-500" />
          Analyzing...
        </span>
      );
    }

    let badgeClass = 'bg-emerald-500/10 text-emerald-600 dark:text-emerald-400 border-emerald-500/20';
    let icon = '🟢';
    let label = 'Aligned';

    if (score < 65 || flaggedRisks >= 2) {
      badgeClass = 'bg-rose-500/10 text-rose-600 dark:text-rose-400 border-rose-500/20';
      icon = '🔴';
      label = 'Scope Alert';
    } else if (score <= 85) {
      badgeClass = 'bg-amber-500/10 text-amber-600 dark:text-amber-400 border-amber-500/20';
      icon = '🟡';
      label = 'Moderate';
    }

    return (
      <span
        className={`inline-flex items-center gap-1.5 px-3 py-1 rounded-full text-xs font-bold border shadow-sm ${badgeClass}`}
      >
        <span>{icon}</span>
        <span>{score}%</span>
        <span className="text-[10px] font-normal opacity-85 hidden xl:inline">({label})</span>
      </span>
    );
  };

  const renderStatus = (status: AuditStatus) => {
    switch (status) {
      case 'COMPLETED':
        return (
          <span className="inline-flex items-center gap-1 px-2.5 py-1 rounded-full text-[11px] font-bold bg-emerald-500/10 text-emerald-600 dark:text-emerald-400 border border-emerald-500/20">
            <CheckCircle2 className="w-3 h-3" /> COMPLETED
          </span>
        );
      case 'ANALYZING':
        return (
          <span className="inline-flex items-center gap-1 px-2.5 py-1 rounded-full text-[11px] font-bold bg-teal-500/10 text-teal-600 dark:text-teal-400 border border-teal-500/20 animate-pulse">
            <Clock className="w-3 h-3 animate-spin" /> ANALYZING
          </span>
        );
      case 'PENDING':
        return (
          <span className="inline-flex items-center gap-1 px-2.5 py-1 rounded-full text-[11px] font-bold bg-amber-500/10 text-amber-600 dark:text-amber-400 border border-amber-500/20">
            <Clock className="w-3 h-3" /> PENDING
          </span>
        );
      case 'FAILED':
        return (
          <span className="inline-flex items-center gap-1 px-2.5 py-1 rounded-full text-[11px] font-bold bg-rose-500/10 text-rose-600 dark:text-rose-400 border border-rose-500/20">
            <AlertTriangle className="w-3 h-3" /> FAILED
          </span>
        );
    }
  };

  const handleSeedClick = () => {
    confetti({
      particleCount: 50,
      spread: 70,
      origin: { y: 0.6 },
      colors: ['#10B981', '#06B6D4', '#F59E0B'],
    });
    if (onSeedDemo) onSeedDemo();
  };

  return (
    <div className="rounded-2xl glass-panel border border-slate-200/90 dark:border-slate-800/90 shadow-xl overflow-hidden transition-colors">
      {/* Header, Search & Filter Bar */}
      <div className="p-5 border-b border-slate-200/80 dark:border-slate-800/80 flex flex-col lg:flex-row items-start lg:items-center justify-between gap-4">
        <div>
          <h2 className="text-base font-black text-slate-900 dark:text-white flex items-center gap-2">
            <span>Pull Request Integrity Audits</span>
            <span className="text-xs font-semibold px-2 py-0.5 rounded-full bg-slate-100 dark:bg-slate-800 text-slate-600 dark:text-slate-300">
              {totalElements} PRs evaluated
            </span>
          </h2>
          <p className="text-xs text-slate-500 dark:text-slate-400 mt-0.5">
            Real-time AST blast-radius scans, intent verification, and security guardrail checks
          </p>
        </div>

        {/* Search & Quick Filters */}
        <div className="flex flex-col sm:flex-row items-stretch sm:items-center gap-2.5 w-full lg:w-auto">
          {/* Filter Pills */}
          <div className="flex items-center bg-slate-100 dark:bg-slate-900 p-1 rounded-xl text-xs font-semibold text-slate-600 dark:text-slate-400">
            <button
              onClick={() => onStatusFilterChange('ALL')}
              className={`px-2.5 py-1 rounded-lg transition-all cursor-pointer ${
                statusFilter === 'ALL'
                  ? 'bg-white dark:bg-slate-800 text-slate-900 dark:text-white shadow-sm font-bold'
                  : 'hover:text-slate-900 dark:hover:text-white'
              }`}
            >
              All
            </button>
            <button
              onClick={() => onStatusFilterChange('APPROVED')}
              className={`px-2.5 py-1 rounded-lg transition-all cursor-pointer ${
                statusFilter === 'APPROVED'
                  ? 'bg-white dark:bg-slate-800 text-emerald-600 dark:text-emerald-400 shadow-sm font-bold'
                  : 'hover:text-slate-900 dark:hover:text-white'
              }`}
            >
              🟢 Safe
            </button>
            <button
              onClick={() => onStatusFilterChange('WARNING')}
              className={`px-2.5 py-1 rounded-lg transition-all cursor-pointer ${
                statusFilter === 'WARNING'
                  ? 'bg-white dark:bg-slate-800 text-amber-600 dark:text-amber-400 shadow-sm font-bold'
                  : 'hover:text-slate-900 dark:hover:text-white'
              }`}
            >
              🟡 Review
            </button>
            <button
              onClick={() => onStatusFilterChange('CRITICAL')}
              className={`px-2.5 py-1 rounded-lg transition-all cursor-pointer ${
                statusFilter === 'CRITICAL'
                  ? 'bg-white dark:bg-slate-800 text-rose-600 dark:text-rose-400 shadow-sm font-bold'
                  : 'hover:text-slate-900 dark:hover:text-white'
              }`}
            >
              🔴 Blocked
            </button>
            <button
              onClick={() => onStatusFilterChange('RISKS')}
              className={`px-2.5 py-1 rounded-lg transition-all cursor-pointer ${
                statusFilter === 'RISKS'
                  ? 'bg-white dark:bg-slate-800 text-rose-600 dark:text-rose-400 shadow-sm font-bold'
                  : 'hover:text-slate-900 dark:hover:text-white'
              }`}
            >
              ⚠️ Risks
            </button>
          </div>

          {/* Search Box */}
          <div className="relative w-full sm:w-72">
            <Search className="w-4 h-4 text-slate-400 absolute left-3 top-1/2 -translate-y-1/2 pointer-events-none" />
            <input
              type="text"
              value={searchTerm}
              onChange={(e) => setSearchTerm(e.target.value)}
              placeholder="Search title, repo, or PR #..."
              className="w-full pl-9 pr-4 py-2 bg-slate-50 dark:bg-slate-900 border border-slate-200 dark:border-slate-800 rounded-xl text-xs text-slate-900 dark:text-white placeholder-slate-400 focus:outline-none focus:ring-1 focus:ring-emerald-500 shadow-sm transition-all"
            />
          </div>
        </div>
      </div>

      {/* Table */}
      <div className="overflow-x-auto">
        <table className="w-full text-left border-collapse">
          <thead>
            <tr className="border-b border-slate-200/80 dark:border-slate-800/80 bg-slate-50/60 dark:bg-slate-900/60 text-[11px] font-bold text-slate-500 dark:text-slate-400 uppercase tracking-wider">
              <th className="py-3.5 px-6">Pull Request</th>
              <th className="py-3.5 px-4">Repository</th>
              <th className="py-3.5 px-4">Intent Match Score</th>
              <th className="py-3.5 px-4">Flagged Risks</th>
              <th className="py-3.5 px-4">Status</th>
              <th className="py-3.5 px-6 text-right">Action</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-slate-100 dark:divide-slate-800/60 text-sm">
            {isLoading ? (
              // Loading Skeleton
              [...Array(4)].map((_, i) => (
                <tr key={i} className="animate-pulse">
                  <td className="py-4 px-6">
                    <div className="h-4 bg-slate-200 dark:bg-slate-800 rounded w-3/4 mb-2"></div>
                    <div className="h-3 bg-slate-200 dark:bg-slate-800 rounded w-1/3"></div>
                  </td>
                  <td className="py-4 px-4">
                    <div className="h-4 bg-slate-200 dark:bg-slate-800 rounded w-28"></div>
                  </td>
                  <td className="py-4 px-4">
                    <div className="h-6 bg-slate-200 dark:bg-slate-800 rounded-full w-20"></div>
                  </td>
                  <td className="py-4 px-4">
                    <div className="h-4 bg-slate-200 dark:bg-slate-800 rounded w-16"></div>
                  </td>
                  <td className="py-4 px-4">
                    <div className="h-4 bg-slate-200 dark:bg-slate-800 rounded w-20"></div>
                  </td>
                  <td className="py-4 px-6 text-right">
                    <div className="h-6 bg-slate-200 dark:bg-slate-800 rounded w-12 ml-auto"></div>
                  </td>
                </tr>
              ))
            ) : filteredAudits.length === 0 ? (
              <tr>
                <td colSpan={6} className="text-center py-16 px-4">
                  <div className="max-w-md mx-auto space-y-3">
                    <div className="w-12 h-12 rounded-2xl bg-emerald-500/10 text-emerald-600 dark:text-emerald-400 border border-emerald-500/20 flex items-center justify-center mx-auto shadow-sm">
                      <Sparkles className="w-6 h-6" />
                    </div>
                    <h3 className="text-sm font-bold text-slate-800 dark:text-slate-200">
                      No matching PR audits found
                    </h3>
                    <p className="text-xs text-slate-500 dark:text-slate-400">
                      {searchTerm || statusFilter !== 'ALL'
                        ? 'Try clearing your search query or switching the status filter.'
                        : 'Your database is fresh and ready. Click below to instantly load enterprise PR audits.'}
                    </p>
                    <div className="pt-2 flex justify-center">
                      <button
                        onClick={handleSeedClick}
                        className="inline-flex items-center gap-2 px-4 py-2 rounded-xl bg-gradient-to-r from-emerald-600 via-teal-600 to-cyan-600 hover:from-emerald-500 hover:to-cyan-500 text-white text-xs font-bold shadow-lg shadow-emerald-500/20 transition-all cursor-pointer"
                      >
                        <Zap className="w-4 h-4" />
                        <span>Populate Enterprise Demo Audits</span>
                      </button>
                    </div>
                  </div>
                </td>
              </tr>
            ) : (
              filteredAudits.map((audit) => (
                <tr
                  key={audit.id}
                  onClick={() => onSelectAudit(audit)}
                  className="hover:bg-slate-50/80 dark:hover:bg-slate-800/40 transition-colors cursor-pointer group"
                >
                  {/* PR Title & Metadata */}
                  <td className="py-4 px-6 max-w-sm sm:max-w-md">
                    <div className="flex items-start gap-3">
                      <div className="p-2 rounded-xl bg-slate-100 dark:bg-slate-800 text-slate-600 dark:text-slate-300 group-hover:bg-emerald-600 group-hover:text-white transition-colors mt-0.5 shrink-0 shadow-sm">
                        <GitPullRequest className="w-4 h-4" />
                      </div>
                      <div className="min-w-0">
                        <span className="font-bold text-slate-900 dark:text-white text-xs block truncate group-hover:text-emerald-600 dark:group-hover:text-emerald-400 transition-colors">
                          {audit.prTitle}
                        </span>
                        <div className="flex items-center gap-2 mt-1 text-[11px] text-slate-500 dark:text-slate-400">
                          <span className="font-mono text-emerald-600 dark:text-emerald-400 font-bold">
                            #{audit.pullRequestNumber}
                          </span>
                          <span>•</span>
                          <button
                            onClick={(e) => copySha(audit.commitSha, e)}
                            className="inline-flex items-center gap-1 font-mono hover:text-slate-900 dark:hover:text-white transition-colors"
                            title="Copy commit SHA"
                          >
                            <GitCommit className="w-3 h-3 text-slate-400" />
                            <span>{audit.commitSha.substring(0, 7)}</span>
                            {copiedSha === audit.commitSha ? (
                              <Check className="w-3 h-3 text-emerald-500" />
                            ) : (
                              <Copy className="w-3 h-3 opacity-0 group-hover:opacity-100 transition-opacity" />
                            )}
                          </button>
                        </div>
                      </div>
                    </div>
                  </td>

                  {/* Repository */}
                  <td className="py-4 px-4 whitespace-nowrap font-mono text-xs text-slate-600 dark:text-slate-300 font-medium">
                    {audit.repositoryName}
                  </td>

                  {/* Intent Score */}
                  <td className="py-4 px-4 whitespace-nowrap">
                    {renderIntentMatchScore(audit.intentMatchScore, audit.flaggedRisksCount)}
                  </td>

                  {/* Flagged Risks */}
                  <td className="py-4 px-4 whitespace-nowrap">
                    {audit.flaggedRisksCount > 0 ? (
                      <span className="inline-flex items-center gap-1.5 px-2.5 py-1 rounded-full text-xs font-bold bg-rose-500/10 text-rose-600 dark:text-rose-400 border border-rose-500/20">
                        <AlertTriangle className="w-3 h-3" />
                        {audit.flaggedRisksCount} risks
                      </span>
                    ) : (
                      <span className="text-xs text-emerald-600 dark:text-emerald-400 font-semibold inline-flex items-center gap-1">
                        <CheckCircle2 className="w-3 h-3" /> 0 risks
                      </span>
                    )}
                  </td>

                  {/* Status */}
                  <td className="py-4 px-4 whitespace-nowrap">{renderStatus(audit.status)}</td>

                  {/* Action */}
                  <td className="py-4 px-6 whitespace-nowrap text-right">
                    <button className="inline-flex items-center gap-1 text-xs font-bold text-emerald-600 dark:text-emerald-400 group-hover:translate-x-1 transition-all">
                      <span>Inspect</span>
                      <ChevronRight className="w-4 h-4" />
                    </button>
                  </td>
                </tr>
              ))
            )}
          </tbody>
        </table>
      </div>

      {/* Pagination Footer */}
      {totalPages > 1 && (
        <div className="p-4 border-t border-slate-200/80 dark:border-slate-800/80 bg-slate-50/50 dark:bg-slate-900/50 flex items-center justify-between">
          <span className="text-xs font-medium text-slate-500 dark:text-slate-400">
            Page {currentPage + 1} of {totalPages}
          </span>
          <div className="flex items-center gap-2">
            <button
              onClick={() => onPageChange(Math.max(0, currentPage - 1))}
              disabled={currentPage === 0}
              className="px-3 py-1.5 rounded-xl bg-white dark:bg-slate-800 border border-slate-200 dark:border-slate-700 hover:bg-slate-100 dark:hover:bg-slate-700 disabled:opacity-40 text-xs font-semibold text-slate-700 dark:text-slate-200 flex items-center gap-1 shadow-sm transition-all"
            >
              <ChevronLeft className="w-3.5 h-3.5" /> Previous
            </button>
            <button
              onClick={() => onPageChange(Math.min(totalPages - 1, currentPage + 1))}
              disabled={currentPage >= totalPages - 1}
              className="px-3 py-1.5 rounded-xl bg-white dark:bg-slate-800 border border-slate-200 dark:border-slate-700 hover:bg-slate-100 dark:hover:bg-slate-700 disabled:opacity-40 text-xs font-semibold text-slate-700 dark:text-slate-200 flex items-center gap-1 shadow-sm transition-all"
            >
              Next <ChevronRight className="w-3.5 h-3.5" />
            </button>
          </div>
        </div>
      )}
    </div>
  );
};

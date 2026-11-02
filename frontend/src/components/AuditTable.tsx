import React, { useState } from 'react';
import {
  GitPullRequest,
  GitCommit,
  AlertTriangle,
  CheckCircle2,
  Clock,
  ChevronRight,
  Copy,
  Check,
  Search,
} from 'lucide-react';
import { AuditRecordSummary, AuditStatus } from '../types/audit';

interface AuditTableProps {
  audits: AuditRecordSummary[];
  onSelectAudit: (audit: AuditRecordSummary) => void;
  isLoading: boolean;
}

export const AuditTable: React.FC<AuditTableProps> = ({
  audits,
  onSelectAudit,
  isLoading,
}) => {
  const [searchTerm, setSearchTerm] = useState('');
  const [copiedSha, setCopiedSha] = useState<string | null>(null);

  const copyToClipboard = (sha: string, e: React.MouseEvent) => {
    e.stopPropagation();
    navigator.clipboard.writeText(sha);
    setCopiedSha(sha);
    setTimeout(() => setCopiedSha(null), 2000);
  };

  const filteredAudits = audits.filter(
    (a) =>
      a.prTitle.toLowerCase().includes(searchTerm.toLowerCase()) ||
      a.repositoryName.toLowerCase().includes(searchTerm.toLowerCase()) ||
      a.pullRequestNumber.toString().includes(searchTerm)
  );

  const renderStatusBadge = (status: AuditStatus) => {
    switch (status) {
      case 'COMPLETED':
        return (
          <span className="inline-flex items-center gap-1.5 px-2.5 py-1 rounded-full text-xs font-semibold bg-emerald-500/10 text-emerald-400 border border-emerald-500/20">
            <CheckCircle2 className="w-3.5 h-3.5" />
            COMPLETED
          </span>
        );
      case 'ANALYZING':
        return (
          <span className="inline-flex items-center gap-1.5 px-2.5 py-1 rounded-full text-xs font-semibold bg-blue-500/10 text-blue-400 border border-blue-500/20 animate-pulse">
            <Clock className="w-3.5 h-3.5 animate-spin" />
            ANALYZING
          </span>
        );
      case 'PENDING':
        return (
          <span className="inline-flex items-center gap-1.5 px-2.5 py-1 rounded-full text-xs font-semibold bg-amber-500/10 text-amber-400 border border-amber-500/20">
            <Clock className="w-3.5 h-3.5" />
            PENDING
          </span>
        );
      case 'FAILED':
        return (
          <span className="inline-flex items-center gap-1.5 px-2.5 py-1 rounded-full text-xs font-semibold bg-rose-500/10 text-rose-400 border border-rose-500/20">
            <AlertTriangle className="w-3.5 h-3.5" />
            FAILED
          </span>
        );
    }
  };

  const renderScoreBadge = (score: number | null, flaggedRisks: number) => {
    if (score === null) {
      return (
        <span className="text-xs font-medium text-gray-500 italic">Calculating...</span>
      );
    }

    let color = 'text-emerald-400 bg-emerald-500/10 border-emerald-500/20';
    let icon = '🟢';
    if (score < 60 || flaggedRisks >= 2) {
      color = 'text-rose-400 bg-rose-500/10 border-rose-500/20';
      icon = '🔴';
    } else if (score < 80) {
      color = 'text-amber-400 bg-amber-500/10 border-amber-500/20';
      icon = '🟡';
    }

    return (
      <span
        className={`inline-flex items-center gap-1.5 px-2.5 py-1 rounded-lg text-xs font-bold border ${color}`}
      >
        <span>{icon}</span>
        <span>{score}%</span>
      </span>
    );
  };

  const formatRelativeTime = (isoString: string) => {
    const diffMs = Date.now() - new Date(isoString).getTime();
    const diffMins = Math.floor(diffMs / 60000);
    if (diffMins < 1) return 'Just now';
    if (diffMins < 60) return `${diffMins}m ago`;
    const diffHours = Math.floor(diffMins / 60);
    if (diffHours < 24) return `${diffHours}h ago`;
    return `${Math.floor(diffHours / 24)}d ago`;
  };

  return (
    <div className="rounded-2xl bg-[#111827] border border-gray-800 shadow-xl overflow-hidden">
      {/* Table Toolbar */}
      <div className="p-4 sm:p-5 border-b border-gray-800 flex flex-col sm:flex-row items-center justify-between gap-4">
        <div>
          <h2 className="text-base font-bold text-white flex items-center gap-2">
            <span>Pull Request Audits</span>
            <span className="text-xs font-normal text-gray-400">
              ({filteredAudits.length} total)
            </span>
          </h2>
          <p className="text-xs text-gray-400 mt-0.5">
            Automated AST blast-radius scans and semantic AI integrity audits
          </p>
        </div>

        {/* Search Bar */}
        <div className="relative w-full sm:w-72">
          <Search className="w-4 h-4 text-gray-400 absolute left-3 top-1/2 -translate-y-1/2 pointer-events-none" />
          <input
            type="text"
            value={searchTerm}
            onChange={(e) => setSearchTerm(e.target.value)}
            placeholder="Search PR title, repo, or #..."
            className="w-full pl-9 pr-4 py-2 bg-gray-900 border border-gray-700/80 rounded-xl text-xs text-white placeholder-gray-500 focus:outline-none focus:border-blue-500 focus:ring-1 focus:ring-blue-500 transition-all"
          />
        </div>
      </div>

      {/* Table */}
      <div className="overflow-x-auto">
        <table className="w-full text-left border-collapse">
          <thead>
            <tr className="border-b border-gray-800/80 bg-gray-900/40 text-[11px] font-semibold text-gray-400 uppercase tracking-wider">
              <th className="py-3.5 px-4 sm:px-6">Pull Request</th>
              <th className="py-3.5 px-4">Repository</th>
              <th className="py-3.5 px-4">Intent Score</th>
              <th className="py-3.5 px-4">Flagged Risks</th>
              <th className="py-3.5 px-4">Status</th>
              <th className="py-3.5 px-4">Audited</th>
              <th className="py-3.5 px-4 text-right">Actions</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-gray-800/50 text-sm">
            {isLoading ? (
              <tr>
                <td colSpan={7} className="text-center py-12 text-gray-400">
                  <div className="inline-flex items-center gap-2 text-xs">
                    <Clock className="w-4 h-4 animate-spin text-blue-500" />
                    <span>Loading audit records from database...</span>
                  </div>
                </td>
              </tr>
            ) : filteredAudits.length === 0 ? (
              <tr>
                <td colSpan={7} className="text-center py-12 text-gray-400">
                  <p className="text-sm font-medium text-gray-300">No PR audits found</p>
                  <p className="text-xs text-gray-500 mt-1">
                    Ingest a GitHub webhook or use the simulator to trigger an audit.
                  </p>
                </td>
              </tr>
            ) : (
              filteredAudits.map((audit) => (
                <tr
                  key={audit.id}
                  onClick={() => onSelectAudit(audit)}
                  className="hover:bg-gray-800/40 transition-colors cursor-pointer group"
                >
                  {/* PR Title & Number */}
                  <td className="py-4 px-4 sm:px-6 max-w-xs sm:max-w-md">
                    <div className="flex items-start gap-2.5">
                      <div className="p-1.5 rounded-lg bg-gray-800 text-gray-300 group-hover:bg-blue-600 group-hover:text-white transition-colors mt-0.5 shrink-0">
                        <GitPullRequest className="w-3.5 h-3.5" />
                      </div>
                      <div className="min-w-0">
                        <div className="flex items-center gap-2">
                          <span className="font-semibold text-white text-xs truncate group-hover:text-blue-400 transition-colors">
                            {audit.prTitle}
                          </span>
                        </div>
                        <div className="flex items-center gap-2 mt-1 text-[11px] text-gray-400">
                          <span className="font-mono text-gray-300 font-medium">
                            #{audit.pullRequestNumber}
                          </span>
                          <span>•</span>
                          <button
                            onClick={(e) => copyToClipboard(audit.commitSha, e)}
                            className="inline-flex items-center gap-1 font-mono hover:text-white text-gray-400 transition-colors"
                            title="Copy full commit SHA"
                          >
                            <GitCommit className="w-3 h-3" />
                            <span>{audit.commitSha.substring(0, 7)}</span>
                            {copiedSha === audit.commitSha ? (
                              <Check className="w-3 h-3 text-emerald-400" />
                            ) : (
                              <Copy className="w-3 h-3 opacity-0 group-hover:opacity-100 transition-opacity" />
                            )}
                          </button>
                        </div>
                      </div>
                    </div>
                  </td>

                  {/* Repository */}
                  <td className="py-4 px-4 whitespace-nowrap text-xs text-gray-300 font-mono">
                    {audit.repositoryName}
                  </td>

                  {/* Intent Score */}
                  <td className="py-4 px-4 whitespace-nowrap">
                    {renderScoreBadge(audit.intentMatchScore, audit.flaggedRisksCount)}
                  </td>

                  {/* Flagged Risks */}
                  <td className="py-4 px-4 whitespace-nowrap">
                    {audit.flaggedRisksCount > 0 ? (
                      <span className="inline-flex items-center gap-1 px-2 py-0.5 rounded text-xs font-semibold bg-rose-500/10 text-rose-400 border border-rose-500/20">
                        <AlertTriangle className="w-3 h-3" />
                        {audit.flaggedRisksCount} flagged
                      </span>
                    ) : (
                      <span className="text-xs text-gray-500 font-medium">0 risks</span>
                    )}
                  </td>

                  {/* Status */}
                  <td className="py-4 px-4 whitespace-nowrap">
                    {renderStatusBadge(audit.status)}
                  </td>

                  {/* Audited Time */}
                  <td className="py-4 px-4 whitespace-nowrap text-xs text-gray-400">
                    {formatRelativeTime(audit.createdAt)}
                  </td>

                  {/* Actions */}
                  <td className="py-4 px-4 whitespace-nowrap text-right">
                    <button className="inline-flex items-center gap-1 text-xs font-semibold text-blue-400 group-hover:text-blue-300 group-hover:translate-x-0.5 transition-all">
                      <span>Inspect</span>
                      <ChevronRight className="w-3.5 h-3.5" />
                    </button>
                  </td>
                </tr>
              ))
            )}
          </tbody>
        </table>
      </div>
    </div>
  );
};


import React, { useEffect, useMemo, useState } from 'react';
import { AcceptedApproval } from '../types/audit';
import { auditApi } from '../api/client';
import {
  CheckCircle2,
  Search,
  RefreshCw,
  ShieldCheck,
  UserCheck,
  GitPullRequest,
  FileCode2,
  ArrowRight,
} from 'lucide-react';

interface AcceptedRisksViewProps {
  selectedRepo: string;
  repositories: string[];
  onSelectAuditId: (auditId: string) => void;
}

export const AcceptedRisksView: React.FC<AcceptedRisksViewProps> = ({
  selectedRepo,
  repositories,
  onSelectAuditId,
}) => {
  const [approvals, setApprovals] = useState<AcceptedApproval[]>([]);
  const [isLoading, setIsLoading] = useState<boolean>(true);
  const [repoFilter, setRepoFilter] = useState<string>(selectedRepo || '');
  const [ruleFilter, setRuleFilter] = useState<string>('');
  const [approverFilter, setApproverFilter] = useState<string>('');
  const [searchQuery, setSearchQuery] = useState<string>('');

  useEffect(() => {
    setRepoFilter(selectedRepo || '');
  }, [selectedRepo]);

  const fetchApprovals = async (repo?: string) => {
    setIsLoading(true);
    try {
      const data = await auditApi.getApprovals(repo || undefined);
      setApprovals(data);
    } finally {
      setIsLoading(false);
    }
  };

  useEffect(() => {
    fetchApprovals(repoFilter || undefined);
  }, [repoFilter]);

  const availableRepos = useMemo(() => {
    const set = new Set<string>(repositories);
    approvals.forEach((a) => {
      if (a.repositoryName) set.add(a.repositoryName);
    });
    return Array.from(set).sort();
  }, [repositories, approvals]);

  const availableRules = useMemo(() => {
    const set = new Set<string>();
    approvals.forEach((a) => {
      if (a.ruleId) set.add(a.ruleId);
    });
    return Array.from(set).sort();
  }, [approvals]);

  const availableApprovers = useMemo(() => {
    const set = new Set<string>();
    approvals.forEach((a) => {
      if (a.acceptedBy) set.add(a.acceptedBy);
    });
    return Array.from(set).sort();
  }, [approvals]);

  const filteredApprovals = useMemo(() => {
    const q = searchQuery.trim().toLowerCase();
    return approvals.filter((item) => {
      if (ruleFilter && item.ruleId !== ruleFilter) return false;
      if (approverFilter && item.acceptedBy !== approverFilter) return false;
      if (!q) return true;
      return (
        (item.repositoryName || '').toLowerCase().includes(q) ||
        (item.prTitle || '').toLowerCase().includes(q) ||
        (item.ruleId || '').toLowerCase().includes(q) ||
        (item.filePath || '').toLowerCase().includes(q) ||
        (item.acceptedBy || '').toLowerCase().includes(q) ||
        (item.acceptanceReason || '').toLowerCase().includes(q) ||
        (item.description || '').toLowerCase().includes(q) ||
        `#${item.pullRequestNumber}`.includes(q)
      );
    });
  }, [approvals, ruleFilter, approverFilter, searchQuery]);

  return (
    <div className="space-y-6 animate-fade-in">
      {/* Header Banner */}
      <div className="rounded-3xl p-6 sm:p-7 bg-white/95 dark:bg-[#0E1422]/95 border border-slate-200/90 dark:border-slate-800/90 shadow-sm flex flex-col md:flex-row md:items-center justify-between gap-4">
        <div className="space-y-1.5">
          <div className="inline-flex items-center gap-2 px-3 py-1 rounded-full bg-emerald-500/10 text-emerald-700 dark:text-emerald-400 border border-emerald-500/20 text-xs font-bold">
            <ShieldCheck className="w-3.5 h-3.5" />
            <span>Accepted Risks & Maintainer Sign-Off Audit Log</span>
          </div>
          <h1 className="text-xl sm:text-2xl font-black text-slate-900 dark:text-white tracking-tight">
            Inline Risk Approvals ({filteredApprovals.length})
          </h1>
          <p className="text-xs sm:text-sm text-slate-500 dark:text-slate-400 max-w-2xl">
            Findings suppressed via <code className="px-1.5 py-0.5 rounded bg-slate-100 dark:bg-slate-800 font-mono text-xs text-emerald-600 dark:text-emerald-400">/agenttrace accept &lt;RULE_ID&gt; reason: &lt;text&gt;</code> by collaborators with write/admin permission. Accepted risks remain audited with full attribution.
          </p>
        </div>

        <button
          type="button"
          onClick={() => fetchApprovals(repoFilter || undefined)}
          disabled={isLoading}
          className="inline-flex items-center gap-2 px-4 py-2 rounded-xl bg-slate-100 dark:bg-slate-900 hover:bg-slate-200 dark:hover:bg-slate-800 border border-slate-200 dark:border-slate-800 text-xs font-bold text-slate-700 dark:text-slate-200 transition-colors cursor-pointer shrink-0"
        >
          <RefreshCw className={`w-3.5 h-3.5 ${isLoading ? 'animate-spin' : ''}`} />
          <span>Refresh Log</span>
        </button>
      </div>

      {/* Filters Toolbar */}
      <div className="p-4 rounded-2xl bg-white dark:bg-slate-900/70 border border-slate-200 dark:border-slate-800 shadow-sm grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-3">
        <div className="relative">
          <Search className="w-3.5 h-3.5 text-slate-400 absolute left-3 top-1/2 -translate-y-1/2" />
          <input
            type="text"
            value={searchQuery}
            onChange={(e) => setSearchQuery(e.target.value)}
            placeholder="Search rule, file, PR, or reason..."
            className="w-full pl-9 pr-3 py-2 rounded-xl bg-slate-50 dark:bg-slate-950 border border-slate-200 dark:border-slate-800 text-xs text-slate-800 dark:text-slate-200 focus:outline-none focus:ring-1 focus:ring-emerald-500"
          />
        </div>

        <select
          value={repoFilter}
          onChange={(e) => setRepoFilter(e.target.value)}
          className="px-3 py-2 rounded-xl bg-slate-50 dark:bg-slate-950 border border-slate-200 dark:border-slate-800 text-xs font-semibold text-slate-700 dark:text-slate-200 focus:outline-none focus:ring-1 focus:ring-emerald-500 cursor-pointer"
        >
          <option value="">All Repositories</option>
          {availableRepos.map((repo) => (
            <option key={repo} value={repo}>
              {repo}
            </option>
          ))}
        </select>

        <select
          value={ruleFilter}
          onChange={(e) => setRuleFilter(e.target.value)}
          className="px-3 py-2 rounded-xl bg-slate-50 dark:bg-slate-950 border border-slate-200 dark:border-slate-800 text-xs font-semibold text-slate-700 dark:text-slate-200 focus:outline-none focus:ring-1 focus:ring-emerald-500 cursor-pointer"
        >
          <option value="">All Rule IDs</option>
          {availableRules.map((rule) => (
            <option key={rule} value={rule}>
              {rule}
            </option>
          ))}
        </select>

        <select
          value={approverFilter}
          onChange={(e) => setApproverFilter(e.target.value)}
          className="px-3 py-2 rounded-xl bg-slate-50 dark:bg-slate-950 border border-slate-200 dark:border-slate-800 text-xs font-semibold text-slate-700 dark:text-slate-200 focus:outline-none focus:ring-1 focus:ring-emerald-500 cursor-pointer"
        >
          <option value="">All Approvers</option>
          {availableApprovers.map((user) => (
            <option key={user} value={user}>
              @{user}
            </option>
          ))}
        </select>
      </div>

      {/* Results List */}
      {isLoading ? (
        <div className="p-12 rounded-2xl bg-white dark:bg-slate-900/60 border border-slate-200 dark:border-slate-800 text-center text-xs text-slate-500">
          Loading accepted risk approvals...
        </div>
      ) : filteredApprovals.length === 0 ? (
        <div className="p-12 rounded-2xl bg-white dark:bg-slate-900/60 border border-slate-200 dark:border-slate-800 text-center space-y-2">
          <CheckCircle2 className="w-8 h-8 text-emerald-500 mx-auto opacity-80" />
          <p className="text-sm font-bold text-slate-800 dark:text-slate-200">
            No accepted risks recorded
          </p>
          <p className="text-xs text-slate-500 dark:text-slate-400 max-w-md mx-auto">
            When a maintainer with write/admin access comments{' '}
            <code className="font-mono text-emerald-600 dark:text-emerald-400">
              /agenttrace accept AT001 reason: intentional refactor
            </code>{' '}
            on a pull request, the signed approval appears here.
          </p>
        </div>
      ) : (
        <div className="rounded-2xl bg-white dark:bg-[#0E1422] border border-slate-200 dark:border-slate-800 shadow-sm divide-y divide-slate-200/80 dark:divide-slate-800/80 overflow-hidden">
          {filteredApprovals.map((item) => (
            <div
              key={item.findingId}
              className="p-4 sm:p-5 hover:bg-slate-50/80 dark:hover:bg-slate-900/40 transition-colors flex flex-col lg:flex-row lg:items-center justify-between gap-4"
            >
              <div className="space-y-1.5 flex-1 min-w-0">
                <div className="flex items-center gap-2 flex-wrap">
                  <span className="px-2 py-0.5 rounded-md text-[10px] font-bold tracking-wider bg-emerald-500/15 text-emerald-700 dark:text-emerald-300 border border-emerald-500/30">
                    ACCEPTED
                  </span>
                  {item.ruleId && (
                    <span className="font-mono text-[11px] font-bold px-2 py-0.5 rounded-md bg-slate-100 dark:bg-slate-800 text-slate-800 dark:text-slate-200">
                      {item.ruleId}
                    </span>
                  )}
                  <span className="text-[11px] font-bold text-slate-500 dark:text-slate-400">
                    {item.severity}
                  </span>
                  <span className="inline-flex items-center gap-1 text-xs font-semibold text-slate-700 dark:text-slate-300">
                    <GitPullRequest className="w-3.5 h-3.5 text-cyan-500" />
                    {item.repositoryName} #{item.pullRequestNumber}
                  </span>
                </div>

                <p className="text-sm font-bold text-slate-900 dark:text-white truncate">
                  {item.description}
                </p>

                <div className="flex items-center gap-4 flex-wrap text-xs text-slate-500 dark:text-slate-400">
                  {item.filePath && (
                    <span className="inline-flex items-center gap-1 font-mono">
                      <FileCode2 className="w-3.5 h-3.5" />
                      {item.filePath}
                      {item.lineNumber ? `:${item.lineNumber}` : ''}
                    </span>
                  )}
                  <span className="inline-flex items-center gap-1 text-emerald-700 dark:text-emerald-400 font-semibold">
                    <UserCheck className="w-3.5 h-3.5" />
                    @{item.acceptedBy}
                  </span>
                  {item.acceptedAt && (
                    <span>{new Date(item.acceptedAt).toLocaleString()}</span>
                  )}
                </div>

                <p className="text-xs text-slate-700 dark:text-slate-300 bg-slate-50 dark:bg-slate-900/80 border border-slate-200/70 dark:border-slate-800 rounded-xl px-3 py-2 mt-1">
                  <strong className="text-slate-900 dark:text-white">Reason:</strong>{' '}
                  {item.acceptanceReason}
                </p>
              </div>

              <button
                type="button"
                onClick={() => onSelectAuditId(item.auditId)}
                className="inline-flex items-center gap-1.5 px-3.5 py-2 rounded-xl bg-slate-900 dark:bg-white text-white dark:text-slate-900 text-xs font-bold hover:opacity-90 transition-opacity cursor-pointer shrink-0 self-start lg:self-center"
              >
                <span>Inspect PR</span>
                <ArrowRight className="w-3.5 h-3.5" />
              </button>
            </div>
          ))}
        </div>
      )}
    </div>
  );
};

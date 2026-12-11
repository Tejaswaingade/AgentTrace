import React, { useState } from 'react';
import { RiskFinding, RiskSeverity } from '../types/audit';
import {
  AlertOctagon,
  AlertTriangle,
  Info,
  ChevronDown,
  ChevronUp,
  CheckCircle2,
  Wrench,
  ShieldAlert,
  ShieldCheck,
  Lock,
  GitBranch,
} from 'lucide-react';

interface RiskRegisterProps {
  findings: RiskFinding[];
}

export const RiskRegister: React.FC<RiskRegisterProps> = ({ findings }) => {
  const [selectedSeverity, setSelectedSeverity] = useState<'ALL' | 'ACCEPTED' | RiskSeverity>('ALL');
  const [expandedId, setExpandedId] = useState<string | null>(null);

  const toggleExpand = (id: string) => {
    setExpandedId(expandedId === id ? null : id);
  };

  const filteredFindings = findings.filter((f) => {
    if (selectedSeverity === 'ALL') return true;
    if (selectedSeverity === 'ACCEPTED') return f.status === 'ACCEPTED';
    return f.severity === selectedSeverity;
  });

  const getRemediationAdvice = (category: string) => {
    switch (category) {
      case 'ARCHITECTURAL_VIOLATION':
        return 'Restore the stripped transaction or security boundary (@Transactional, @PreAuthorize, @Secured) or provide explicit architectural sign-off.';
      case 'DROPPED_ERROR_BOUNDARY':
        return 'Re-introduce Objects.requireNonNull() or defensive null-checks before accessing object properties to avoid NullPointerExceptions.';
      case 'UNREQUESTED_SCOPE_CREEP':
        return 'Revert unauthorized changes to security, build, or configuration files not mentioned in the stated PR scope, or separate them into an independent pull request.';
      case 'PHANTOM_API':
        return 'Verify that all referenced third-party packages and method calls exist in the project dependencies and are not hallucinated signatures.';
      default:
        return 'Review code delta against repository architectural standards.';
    }
  };

  const criticalCount = findings.filter((f) => f.severity === 'CRITICAL' && f.status !== 'ACCEPTED').length;
  const warningCount = findings.filter((f) => f.severity === 'WARNING' && f.status !== 'ACCEPTED').length;
  const infoCount = findings.filter((f) => f.severity === 'INFO' && f.status !== 'ACCEPTED').length;
  const acceptedCount = findings.filter((f) => f.status === 'ACCEPTED').length;

  return (
    <div className="space-y-4">
      {/* Filters Toolbar */}
      <div className="flex flex-col sm:flex-row items-start sm:items-center justify-between gap-3 p-3.5 rounded-2xl bg-white dark:bg-slate-900/80 border border-slate-200 dark:border-slate-800 shadow-sm transition-colors">
        <div className="flex items-center gap-2">
          <ShieldAlert className="w-4 h-4 text-rose-500" />
          <span className="text-xs font-bold text-slate-800 dark:text-slate-200">
            Integrity & Regression Register ({findings.length})
          </span>
        </div>

        <div className="flex items-center gap-1.5 flex-wrap">
          <button
            onClick={() => setSelectedSeverity('ALL')}
            className={`px-3 py-1 rounded-xl text-xs font-bold transition-all cursor-pointer ${
              selectedSeverity === 'ALL'
                ? 'bg-slate-900 dark:bg-white text-white dark:text-slate-900 shadow-sm'
                : 'bg-slate-100 dark:bg-slate-800 text-slate-600 dark:text-slate-400 hover:text-slate-900 dark:hover:text-white'
            }`}
          >
            All ({findings.length})
          </button>
          <button
            onClick={() => setSelectedSeverity('CRITICAL')}
            className={`px-3 py-1 rounded-xl text-xs font-bold transition-all cursor-pointer ${
              selectedSeverity === 'CRITICAL'
                ? 'bg-rose-600 text-white shadow-sm'
                : 'bg-rose-500/10 text-rose-600 dark:text-rose-400 hover:bg-rose-500/20'
            }`}
          >
            Critical ({criticalCount})
          </button>
          <button
            onClick={() => setSelectedSeverity('WARNING')}
            className={`px-3 py-1 rounded-xl text-xs font-bold transition-all cursor-pointer ${
              selectedSeverity === 'WARNING'
                ? 'bg-amber-600 text-white shadow-sm'
                : 'bg-amber-500/10 text-amber-600 dark:text-amber-400 hover:bg-amber-500/20'
            }`}
          >
            Warnings ({warningCount})
          </button>
          <button
            onClick={() => setSelectedSeverity('INFO')}
            className={`px-3 py-1 rounded-xl text-xs font-bold transition-all cursor-pointer ${
              selectedSeverity === 'INFO'
                ? 'bg-cyan-600 text-white shadow-sm'
                : 'bg-cyan-500/10 text-cyan-600 dark:text-cyan-400 hover:bg-cyan-500/20'
            }`}
          >
            Info ({infoCount})
          </button>
          <button
            onClick={() => setSelectedSeverity('ACCEPTED')}
            className={`px-3 py-1 rounded-xl text-xs font-bold transition-all cursor-pointer ${
              selectedSeverity === 'ACCEPTED'
                ? 'bg-emerald-600 text-white shadow-sm'
                : 'bg-emerald-500/10 text-emerald-600 dark:text-emerald-400 hover:bg-emerald-500/20'
            }`}
          >
            Accepted ({acceptedCount})
          </button>
        </div>
      </div>

      {/* Accordion Findings List */}
      {filteredFindings.length === 0 ? (
        <div className="space-y-4">
          <div className="text-center py-10 rounded-2xl bg-emerald-500/5 border border-emerald-500/20 text-emerald-600 dark:text-emerald-400 shadow-sm">
            <CheckCircle2 className="w-8 h-8 mx-auto mb-2 opacity-80" />
            <p className="font-bold text-sm">No integrity risks found</p>
            <p className="text-xs text-slate-500 dark:text-slate-400 mt-1">
              All code modifications conform to stated intent and security guardrails.
            </p>
          </div>

          {/* Architectural Guardrails Verified Checklist */}
          <div className="p-5 rounded-2xl bg-white dark:bg-slate-900/60 border border-slate-200 dark:border-slate-800 space-y-3 shadow-sm">
            <div className="flex items-center gap-2">
              <ShieldCheck className="w-4 h-4 text-emerald-500" />
              <h4 className="text-xs font-bold uppercase tracking-wider text-slate-700 dark:text-slate-300">
                Verified Architectural Guardrails (AST & Semantic Gate)
              </h4>
            </div>

            <div className="grid grid-cols-1 sm:grid-cols-2 gap-3 pt-1">
              <div className="p-3 rounded-xl bg-slate-50 dark:bg-slate-900 border border-slate-200 dark:border-slate-800 flex items-start gap-2.5">
                <Lock className="w-4 h-4 text-emerald-500 mt-0.5 shrink-0" />
                <div>
                  <span className="text-xs font-bold text-slate-800 dark:text-slate-200 block">
                    Security Boundaries Preserved
                  </span>
                  <p className="text-[11px] text-slate-500 dark:text-slate-400 mt-0.5">
                    No stripped <code className="text-emerald-600 dark:text-emerald-400 font-mono">@Transactional</code>, <code className="text-emerald-600 dark:text-emerald-400 font-mono">@PreAuthorize</code>, or <code className="text-emerald-600 dark:text-emerald-400 font-mono">@Secured</code> annotations.
                  </p>
                </div>
              </div>

              <div className="p-3 rounded-xl bg-slate-50 dark:bg-slate-900 border border-slate-200 dark:border-slate-800 flex items-start gap-2.5">
                <ShieldCheck className="w-4 h-4 text-emerald-500 mt-0.5 shrink-0" />
                <div>
                  <span className="text-xs font-bold text-slate-800 dark:text-slate-200 block">
                    Defensive Error Invariants Maintained
                  </span>
                  <p className="text-[11px] text-slate-500 dark:text-slate-400 mt-0.5">
                    Zero dropped <code className="text-emerald-600 dark:text-emerald-400 font-mono">Objects.requireNonNull()</code> or null check boundaries.
                  </p>
                </div>
              </div>

              <div className="p-3 rounded-xl bg-slate-50 dark:bg-slate-900 border border-slate-200 dark:border-slate-800 flex items-start gap-2.5">
                <GitBranch className="w-4 h-4 text-emerald-500 mt-0.5 shrink-0" />
                <div>
                  <span className="text-xs font-bold text-slate-800 dark:text-slate-200 block">
                    Zero Scope Creep
                  </span>
                  <p className="text-[11px] text-slate-500 dark:text-slate-400 mt-0.5">
                    Modified files correspond directly to stated PR intent; no untracked configuration edits.
                  </p>
                </div>
              </div>

              <div className="p-3 rounded-xl bg-slate-50 dark:bg-slate-900 border border-slate-200 dark:border-slate-800 flex items-start gap-2.5">
                <CheckCircle2 className="w-4 h-4 text-emerald-500 mt-0.5 shrink-0" />
                <div>
                  <span className="text-xs font-bold text-slate-800 dark:text-slate-200 block">
                    No Phantom API Calls
                  </span>
                  <p className="text-[11px] text-slate-500 dark:text-slate-400 mt-0.5">
                    All method invocations and imported symbols exist in repository classpath.
                  </p>
                </div>
              </div>
            </div>
          </div>
        </div>
      ) : (
        <div className="space-y-2.5">
          {filteredFindings.map((finding) => {
            const isExpanded = expandedId === finding.id;
            const isAccepted = finding.status === 'ACCEPTED';
            const isCritical = finding.severity === 'CRITICAL';
            const isWarning = finding.severity === 'WARNING';

            return (
              <div
                key={finding.id}
                className={`rounded-2xl border transition-all overflow-hidden shadow-sm ${
                  isAccepted
                    ? 'bg-emerald-50/40 dark:bg-emerald-950/15 border-emerald-200 dark:border-emerald-900/50 hover:border-emerald-300 dark:hover:border-emerald-700'
                    : isCritical
                    ? 'bg-rose-50/40 dark:bg-rose-950/20 border-rose-200 dark:border-rose-900/60 hover:border-rose-300 dark:hover:border-rose-700'
                    : isWarning
                    ? 'bg-amber-50/40 dark:bg-amber-950/20 border-amber-200 dark:border-amber-900/60 hover:border-amber-300 dark:hover:border-amber-700'
                    : 'bg-white dark:bg-slate-900/60 border-slate-200 dark:border-slate-800 hover:border-slate-300 dark:hover:border-slate-700'
                }`}
              >
                {/* Accordion Item Header */}
                <button
                  type="button"
                  onClick={() => toggleExpand(finding.id)}
                  className="w-full p-4 flex items-start justify-between gap-3 text-left focus:outline-none cursor-pointer"
                >
                  <div className="flex items-start gap-3">
                    <div className="mt-0.5">
                      {isAccepted ? (
                        <CheckCircle2 className="w-4 h-4 text-emerald-500 shrink-0" />
                      ) : isCritical ? (
                        <AlertOctagon className="w-4 h-4 text-rose-500 shrink-0" />
                      ) : isWarning ? (
                        <AlertTriangle className="w-4 h-4 text-amber-500 shrink-0" />
                      ) : (
                        <Info className="w-4 h-4 text-cyan-500 shrink-0" />
                      )}
                    </div>

                    <div className="space-y-1">
                      <div className="flex items-center gap-2 flex-wrap">
                        {isAccepted && (
                          <span className="px-2 py-0.5 rounded-md text-[10px] font-bold tracking-wider bg-emerald-500/20 text-emerald-700 dark:text-emerald-300 border border-emerald-500/30">
                            ACCEPTED
                          </span>
                        )}

                        {finding.ruleId && (
                          <span className="font-mono text-[10px] font-bold px-2 py-0.5 rounded-md bg-slate-200/80 dark:bg-slate-800 text-slate-800 dark:text-slate-200">
                            {finding.ruleId}
                          </span>
                        )}

                        <span
                          className={`px-2 py-0.5 rounded-md text-[10px] font-bold tracking-wider ${
                            isCritical
                              ? 'bg-rose-500/20 text-rose-700 dark:text-rose-300 border border-rose-500/30'
                              : isWarning
                              ? 'bg-amber-500/20 text-amber-700 dark:text-amber-300 border border-amber-500/30'
                              : 'bg-cyan-500/20 text-cyan-700 dark:text-cyan-300 border border-cyan-500/30'
                          }`}
                        >
                          {finding.severity}
                        </span>

                        <span className="font-mono text-xs font-semibold px-2 py-0.5 rounded-md bg-slate-100 dark:bg-black/40 text-slate-700 dark:text-slate-300 border border-slate-200 dark:border-slate-800">
                          {finding.category}
                        </span>

                        {finding.filePath && (
                          <span className="font-mono text-xs text-slate-500 dark:text-slate-400">
                            {finding.filePath}
                            {finding.lineNumber ? `:${finding.lineNumber}` : ''}
                          </span>
                        )}
                      </div>

                      <p className="text-sm font-bold text-slate-900 dark:text-white">
                        {finding.description}
                      </p>

                      {isAccepted && (
                        <div className="mt-1.5 inline-flex items-center gap-1.5 px-2.5 py-1 rounded-lg bg-emerald-500/10 border border-emerald-500/20 text-xs text-emerald-800 dark:text-emerald-300">
                          <ShieldCheck className="w-3.5 h-3.5 text-emerald-600 dark:text-emerald-400 shrink-0" />
                          <span>
                            Approved by <strong>@{finding.acceptedBy || 'maintainer'}</strong>
                            {finding.acceptedAt
                              ? ` on ${new Date(finding.acceptedAt).toLocaleString()}`
                              : ''}
                            {finding.acceptanceReason ? ` — "${finding.acceptanceReason}"` : ''}
                          </span>
                        </div>
                      )}
                    </div>
                  </div>

                  <div className="text-slate-400 p-1">
                    {isExpanded ? (
                      <ChevronUp className="w-4 h-4" />
                    ) : (
                      <ChevronDown className="w-4 h-4" />
                    )}
                  </div>
                </button>

                {/* Accordion Item Details */}
                {isExpanded && (
                  <div className="px-4 pb-4 pt-1 border-t border-slate-200 dark:border-slate-800 space-y-3 text-xs animate-fade-in">
                    {/* Code Snippet */}
                    {finding.codeSnippet && (
                      <div className="space-y-1">
                        <span className="font-semibold text-slate-500 dark:text-slate-400 text-[11px]">
                          Offending Code Snippet:
                        </span>
                        <div className="rounded-xl bg-slate-900 dark:bg-black/70 p-3 font-mono text-rose-400 border border-slate-800 overflow-x-auto leading-relaxed">
                          <pre>{finding.codeSnippet}</pre>
                        </div>
                      </div>
                    )}

                    {/* Actionable Remediation Guidance */}
                    <div className="p-3 rounded-xl bg-cyan-500/10 border border-cyan-500/20 text-cyan-800 dark:text-cyan-300 flex items-start gap-2">
                      <Wrench className="w-4 h-4 text-cyan-600 dark:text-cyan-400 shrink-0 mt-0.5" />
                      <div>
                        <span className="font-bold block text-slate-900 dark:text-white">
                          Actionable Remediation Guidance:
                        </span>
                        <p className="text-slate-700 dark:text-slate-300 mt-0.5 leading-relaxed">
                          {getRemediationAdvice(finding.category)}
                        </p>
                      </div>
                    </div>
                  </div>
                )}
              </div>
            );
          })}
        </div>
      )}
    </div>
  );
};

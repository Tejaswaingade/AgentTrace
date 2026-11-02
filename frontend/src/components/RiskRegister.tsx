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
} from 'lucide-react';

interface RiskRegisterProps {
  findings: RiskFinding[];
}

export const RiskRegister: React.FC<RiskRegisterProps> = ({ findings }) => {
  const [selectedSeverity, setSelectedSeverity] = useState<'ALL' | RiskSeverity>('ALL');
  const [expandedId, setExpandedId] = useState<string | null>(null);

  const toggleExpand = (id: string) => {
    setExpandedId(expandedId === id ? null : id);
  };

  const filteredFindings = findings.filter((f) =>
    selectedSeverity === 'ALL' ? true : f.severity === selectedSeverity
  );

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

  const criticalCount = findings.filter((f) => f.severity === 'CRITICAL').length;
  const warningCount = findings.filter((f) => f.severity === 'WARNING').length;
  const infoCount = findings.filter((f) => f.severity === 'INFO').length;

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
            className={`px-3 py-1 rounded-xl text-xs font-bold transition-all ${
              selectedSeverity === 'ALL'
                ? 'bg-slate-900 dark:bg-white text-white dark:text-slate-900 shadow-sm'
                : 'bg-slate-100 dark:bg-slate-800 text-slate-600 dark:text-slate-400 hover:text-slate-900 dark:hover:text-white'
            }`}
          >
            All ({findings.length})
          </button>
          <button
            onClick={() => setSelectedSeverity('CRITICAL')}
            className={`px-3 py-1 rounded-xl text-xs font-bold transition-all ${
              selectedSeverity === 'CRITICAL'
                ? 'bg-rose-600 text-white shadow-sm'
                : 'bg-rose-500/10 text-rose-600 dark:text-rose-400 hover:bg-rose-500/20'
            }`}
          >
            Critical ({criticalCount})
          </button>
          <button
            onClick={() => setSelectedSeverity('WARNING')}
            className={`px-3 py-1 rounded-xl text-xs font-bold transition-all ${
              selectedSeverity === 'WARNING'
                ? 'bg-amber-600 text-white shadow-sm'
                : 'bg-amber-500/10 text-amber-600 dark:text-amber-400 hover:bg-amber-500/20'
            }`}
          >
            Warnings ({warningCount})
          </button>
          <button
            onClick={() => setSelectedSeverity('INFO')}
            className={`px-3 py-1 rounded-xl text-xs font-bold transition-all ${
              selectedSeverity === 'INFO'
                ? 'bg-cyan-600 text-white shadow-sm'
                : 'bg-cyan-500/10 text-cyan-600 dark:text-cyan-400 hover:bg-cyan-500/20'
            }`}
          >
            Info ({infoCount})
          </button>
        </div>
      </div>

      {/* Accordion Findings List */}
      {filteredFindings.length === 0 ? (
        <div className="text-center py-12 rounded-2xl bg-emerald-500/5 border border-emerald-500/20 text-emerald-600 dark:text-emerald-400 shadow-sm">
          <CheckCircle2 className="w-8 h-8 mx-auto mb-2 opacity-80" />
          <p className="font-bold text-sm">No integrity risks found</p>
          <p className="text-xs text-slate-500 dark:text-slate-400 mt-1">
            All code modifications conform to stated intent and security guardrails.
          </p>
        </div>
      ) : (
        <div className="space-y-2.5">
          {filteredFindings.map((finding) => {
            const isExpanded = expandedId === finding.id;
            const isCritical = finding.severity === 'CRITICAL';
            const isWarning = finding.severity === 'WARNING';

            return (
              <div
                key={finding.id}
                className={`rounded-2xl border transition-all overflow-hidden shadow-sm ${
                  isCritical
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
                  className="w-full p-4 flex items-start justify-between gap-3 text-left focus:outline-none"
                >
                  <div className="flex items-start gap-3">
                    <div className="mt-0.5">
                      {isCritical ? (
                        <AlertOctagon className="w-4 h-4 text-rose-500 shrink-0" />
                      ) : isWarning ? (
                        <AlertTriangle className="w-4 h-4 text-amber-500 shrink-0" />
                      ) : (
                        <Info className="w-4 h-4 text-cyan-500 shrink-0" />
                      )}
                    </div>

                    <div className="space-y-1">
                      <div className="flex items-center gap-2 flex-wrap">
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

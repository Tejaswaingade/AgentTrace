import React, { useState } from 'react';
import {
  X,
  Shield,
  AlertTriangle,
  FileCode,
  CheckCircle2,
  GitCommit,
  GitPullRequest,
  Copy,
  Check,
  FileText,
  Layers,
  Terminal,
} from 'lucide-react';
import { AuditRecordDetail, RiskSeverity } from '../types/audit';

interface AuditDetailModalProps {
  audit: AuditRecordDetail | null;
  onClose: () => void;
}

export const AuditDetailModal: React.FC<AuditDetailModalProps> = ({ audit, onClose }) => {
  const [activeTab, setActiveTab] = useState<'blastRadius' | 'risks' | 'report'>('blastRadius');
  const [copiedReport, setCopiedReport] = useState(false);

  if (!audit) return null;

  const score = audit.intentMatchScore ?? 0;
  const hasCritical = audit.riskFindings.some((f) => f.severity === 'CRITICAL');

  const getScoreBadge = () => {
    if (audit.intentMatchScore === null) return { text: 'N/A', icon: '⚪', color: 'gray' };
    if (score >= 80 && !hasCritical) return { text: `${score}% Approved`, icon: '🟢', color: 'emerald' };
    if (score >= 60 && !hasCritical) return { text: `${score}% Action Required`, icon: '🟡', color: 'amber' };
    return { text: `${score}% Blocked / High Risk`, icon: '🔴', color: 'rose' };
  };

  const badge = getScoreBadge();

  // Generate GitHub Markdown report representation
  const markdownReport = `<!-- agenttrace-pr-audit -->
## 🛡️ AgentTrace Audit Report

**Intent Match Score:** \`[${score}%]\` ${badge.icon}
**Status:** ${score >= 80 && !hasCritical ? 'Approved' : 'Action Required'}

### 📋 Executive Summary
${
  audit.auditSummary
    ? audit.auditSummary
        .split('\n')
        .map((l) => `- ${l.replace(/^[•\s*-]+/, '')}`)
        .join('\n')
    : '- Automated AST blast-radius scan and semantic intent check complete.'
}

### 💥 Blast Radius (AST Structural Changes)
| Class / File | Change Type | Dropped Annotations | Null-Check Deltas |
| :--- | :--- | :--- | :--- |
${
  audit.classModifications.length > 0
    ? audit.classModifications
        .map(
          (m) =>
            `| \`${m.className || m.filePath}\` | ${m.changeType} | ${
              m.droppedAnnotations.length > 0
                ? m.droppedAnnotations.map((a) => `\`${a}\` ⚠️`).join(', ')
                : 'None'
            } | ${
              m.droppedNullChecksCount > 0
                ? `-${m.droppedNullChecksCount} checks removed`
                : '0 checks removed'
            } |`
        )
        .join('\n')
    : '| None | - | None | 0 checks removed |'
}

### ⚠️ Flagged Integrity Risks (${audit.riskFindings.length})
${
  audit.riskFindings.length > 0
    ? audit.riskFindings
        .map(
          (r) =>
            `- **[${r.severity}]** \`${r.filePath}${r.lineNumber ? `:${r.lineNumber}` : ''}\` - ${
              r.description
            }${r.codeSnippet ? ` (Snippet: \`${r.codeSnippet.replace(/\n/g, ' ')}\`)` : ''}`
        )
        .join('\n')
    : '- None. No architectural violations or integrity regressions flagged.'
}

---
*Generated automatically by AgentTrace AI Integrity Gate.*`;

  const copyMarkdown = () => {
    navigator.clipboard.writeText(markdownReport);
    setCopiedReport(true);
    setTimeout(() => setCopiedReport(false), 2000);
  };

  const renderSeverityBadge = (severity: RiskSeverity) => {
    switch (severity) {
      case 'CRITICAL':
        return (
          <span className="px-2 py-0.5 rounded text-[11px] font-bold bg-rose-500/10 text-rose-400 border border-rose-500/20">
            CRITICAL
          </span>
        );
      case 'WARNING':
        return (
          <span className="px-2 py-0.5 rounded text-[11px] font-bold bg-amber-500/10 text-amber-400 border border-amber-500/20">
            WARNING
          </span>
        );
      case 'INFO':
        return (
          <span className="px-2 py-0.5 rounded text-[11px] font-bold bg-blue-500/10 text-blue-400 border border-blue-500/20">
            INFO
          </span>
        );
    }
  };

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center p-3 sm:p-6 bg-black/80 backdrop-blur-sm animate-fade-in">
      <div className="relative w-full max-w-5xl max-h-[92vh] flex flex-col rounded-2xl bg-[#0F172A] border border-gray-800 shadow-2xl overflow-hidden">
        {/* Modal Header */}
        <div className="p-5 sm:p-6 border-b border-gray-800/80 bg-gray-900/50">
          <div className="flex items-start justify-between gap-4">
            <div className="min-w-0">
              <div className="flex items-center gap-2 mb-1.5 flex-wrap">
                <span className="inline-flex items-center gap-1 font-mono text-xs text-blue-400 bg-blue-500/10 border border-blue-500/20 px-2 py-0.5 rounded">
                  <GitPullRequest className="w-3 h-3" />
                  {audit.repositoryName} #{audit.pullRequestNumber}
                </span>
                <span className="inline-flex items-center gap-1 font-mono text-xs text-gray-400 bg-gray-800 px-2 py-0.5 rounded">
                  <GitCommit className="w-3 h-3" />
                  {audit.commitSha.substring(0, 8)}
                </span>
                <span
                  className={`inline-flex items-center gap-1 px-2.5 py-0.5 rounded text-xs font-bold border bg-${badge.color}-500/10 text-${badge.color}-400 border-${badge.color}-500/20`}
                >
                  <span>{badge.icon}</span>
                  <span>{badge.text}</span>
                </span>
              </div>
              <h2 className="text-lg sm:text-xl font-bold text-white tracking-tight">
                {audit.prTitle}
              </h2>
              {audit.prDescription && (
                <p className="text-xs text-gray-400 mt-1 line-clamp-2">
                  {audit.prDescription}
                </p>
              )}
            </div>

            <button
              onClick={onClose}
              className="p-2 rounded-xl text-gray-400 hover:text-white hover:bg-gray-800 transition-colors"
            >
              <X className="w-5 h-5" />
            </button>
          </div>

          {/* Navigation Tabs */}
          <div className="flex items-center gap-2 mt-5 border-b border-gray-800/60 -mb-6 pb-2">
            <button
              onClick={() => setActiveTab('blastRadius')}
              className={`flex items-center gap-2 px-3 py-1.5 rounded-lg text-xs font-semibold transition-all ${
                activeTab === 'blastRadius'
                  ? 'bg-blue-600 text-white shadow-md shadow-blue-600/30'
                  : 'text-gray-400 hover:text-gray-200 hover:bg-gray-800'
              }`}
            >
              <Layers className="w-3.5 h-3.5" />
              <span>AST Blast Radius ({audit.classModifications.length})</span>
            </button>

            <button
              onClick={() => setActiveTab('risks')}
              className={`flex items-center gap-2 px-3 py-1.5 rounded-lg text-xs font-semibold transition-all ${
                activeTab === 'risks'
                  ? 'bg-blue-600 text-white shadow-md shadow-blue-600/30'
                  : 'text-gray-400 hover:text-gray-200 hover:bg-gray-800'
              }`}
            >
              <AlertTriangle className="w-3.5 h-3.5" />
              <span>Flagged Risks ({audit.riskFindings.length})</span>
            </button>

            <button
              onClick={() => setActiveTab('report')}
              className={`flex items-center gap-2 px-3 py-1.5 rounded-lg text-xs font-semibold transition-all ${
                activeTab === 'report'
                  ? 'bg-blue-600 text-white shadow-md shadow-blue-600/30'
                  : 'text-gray-400 hover:text-gray-200 hover:bg-gray-800'
              }`}
            >
              <FileText className="w-3.5 h-3.5" />
              <span>GitHub Bot Markdown Report</span>
            </button>
          </div>
        </div>

        {/* Modal Body / Tab Content */}
        <div className="p-5 sm:p-6 overflow-y-auto space-y-6 flex-1">
          {/* Executive Summary Card */}
          {audit.auditSummary && (
            <div className="p-4 rounded-xl bg-gray-900/60 border border-gray-800">
              <h3 className="text-xs font-bold text-gray-300 uppercase tracking-wider mb-2 flex items-center gap-1.5">
                <Shield className="w-3.5 h-3.5 text-blue-400" />
                <span>AI Staff Architect Summary</span>
              </h3>
              <div className="space-y-1.5 text-xs text-gray-300">
                {audit.auditSummary.split('\n').map((bullet, i) => (
                  <div key={i} className="flex items-start gap-2">
                    <span className="text-blue-400 font-bold">•</span>
                    <span>{bullet.replace(/^[•\s*-]+/, '')}</span>
                  </div>
                ))}
              </div>
            </div>
          )}

          {/* TAB 1: Blast Radius */}
          {activeTab === 'blastRadius' && (
            <div className="space-y-4">
              <div className="flex items-center justify-between">
                <h4 className="text-xs font-bold text-gray-300 uppercase tracking-wider">
                  Modified Java Classes & Method Blast Radius
                </h4>
                <span className="text-xs text-gray-400">
                  JavaParser AST before/after delta inspection
                </span>
              </div>

              {audit.classModifications.length === 0 ? (
                <div className="text-center py-8 text-xs text-gray-500 bg-gray-900/40 rounded-xl border border-gray-800">
                  No structural class modifications detected in this PR.
                </div>
              ) : (
                <div className="space-y-3">
                  {audit.classModifications.map((mod) => (
                    <div
                      key={mod.id}
                      className="p-4 rounded-xl bg-gray-900/50 border border-gray-800 hover:border-gray-700 transition-all"
                    >
                      <div className="flex items-start justify-between gap-3">
                        <div>
                          <div className="flex items-center gap-2">
                            <FileCode className="w-4 h-4 text-indigo-400 shrink-0" />
                            <span className="font-mono text-sm font-bold text-white">
                              {mod.className || 'Java Class'}
                            </span>
                            <span className="px-2 py-0.5 rounded text-[10px] font-bold uppercase tracking-wider bg-indigo-500/10 text-indigo-400 border border-indigo-500/20">
                              {mod.changeType}
                            </span>
                          </div>
                          <p className="font-mono text-xs text-gray-400 mt-1">{mod.filePath}</p>
                        </div>

                        {/* Dropped checks & annotations pills */}
                        <div className="flex flex-col items-end gap-1.5">
                          {mod.droppedAnnotations.length > 0 && (
                            <div className="flex items-center gap-1">
                              {mod.droppedAnnotations.map((ann, i) => (
                                <span
                                  key={i}
                                  className="font-mono text-[11px] font-semibold px-2 py-0.5 rounded bg-rose-500/10 text-rose-400 border border-rose-500/20"
                                >
                                  {ann} ⚠️
                                </span>
                              ))}
                            </div>
                          )}
                          {mod.droppedNullChecksCount > 0 && (
                            <span className="text-[11px] font-semibold px-2 py-0.5 rounded bg-amber-500/10 text-amber-400 border border-amber-500/20">
                              -{mod.droppedNullChecksCount} defensive checks removed
                            </span>
                          )}
                        </div>
                      </div>

                      {/* Affected Methods */}
                      {mod.modifiedMethods && mod.modifiedMethods.length > 0 && (
                        <div className="mt-3 pt-3 border-t border-gray-800/60">
                          <span className="text-[11px] font-medium text-gray-400 block mb-1.5">
                            Affected Method Signatures:
                          </span>
                          <div className="flex flex-wrap gap-1.5">
                            {mod.modifiedMethods.map((method, mi) => (
                              <code
                                key={mi}
                                className="text-[11px] font-mono px-2 py-1 rounded bg-black/40 text-blue-300 border border-gray-800"
                              >
                                {method}
                              </code>
                            ))}
                          </div>
                        </div>
                      )}
                    </div>
                  ))}
                </div>
              )}
            </div>
          )}

          {/* TAB 2: Flagged Integrity Risks */}
          {activeTab === 'risks' && (
            <div className="space-y-4">
              <div className="flex items-center justify-between">
                <h4 className="text-xs font-bold text-gray-300 uppercase tracking-wider">
                  Flagged Architectural Violations & Security Regressions
                </h4>
                <span className="text-xs text-gray-400">
                  {audit.riskFindings.length} issue(s) detected
                </span>
              </div>

              {audit.riskFindings.length === 0 ? (
                <div className="text-center py-12 text-xs text-emerald-400 bg-emerald-500/5 rounded-xl border border-emerald-500/20">
                  <CheckCircle2 className="w-8 h-8 mx-auto mb-2 opacity-80" />
                  <p className="font-bold text-sm">Integrity Gate Passed</p>
                  <p className="text-gray-400 mt-1">
                    No architectural violations, phantom APIs, or dropped boundaries flagged.
                  </p>
                </div>
              ) : (
                <div className="space-y-3">
                  {audit.riskFindings.map((risk) => (
                    <div
                      key={risk.id}
                      className="p-4 rounded-xl bg-gray-900/60 border border-gray-800 hover:border-gray-700 transition-all space-y-2.5"
                    >
                      <div className="flex items-center justify-between gap-2 flex-wrap">
                        <div className="flex items-center gap-2">
                          {renderSeverityBadge(risk.severity)}
                          <span className="font-mono text-xs font-semibold px-2 py-0.5 rounded bg-gray-800 text-gray-300">
                            {risk.category}
                          </span>
                        </div>
                        {risk.filePath && (
                          <span className="font-mono text-xs text-gray-400">
                            {risk.filePath}
                            {risk.lineNumber ? `:${risk.lineNumber}` : ''}
                          </span>
                        )}
                      </div>

                      <p className="text-sm text-gray-200 font-medium">{risk.description}</p>

                      {risk.codeSnippet && (
                        <div className="rounded-lg bg-black/60 p-3 border border-gray-800/80 font-mono text-xs text-rose-300 overflow-x-auto">
                          <pre>{risk.codeSnippet}</pre>
                        </div>
                      )}
                    </div>
                  ))}
                </div>
              )}
            </div>
          )}

          {/* TAB 3: GitHub Bot Markdown Report */}
          {activeTab === 'report' && (
            <div className="space-y-3">
              <div className="flex items-center justify-between">
                <span className="text-xs text-gray-400">
                  Exact review comment automatically posted to GitHub PR thread:
                </span>
                <button
                  onClick={copyMarkdown}
                  className="flex items-center gap-1.5 px-3 py-1.5 rounded-lg bg-gray-800 hover:bg-gray-700 text-gray-200 text-xs font-semibold transition-colors"
                >
                  {copiedReport ? (
                    <>
                      <Check className="w-3.5 h-3.5 text-emerald-400" />
                      <span>Copied!</span>
                    </>
                  ) : (
                    <>
                      <Copy className="w-3.5 h-3.5" />
                      <span>Copy Markdown</span>
                    </>
                  )}
                </button>
              </div>

              <div className="rounded-xl bg-[#090D16] p-4 border border-gray-800 font-mono text-xs text-gray-300 overflow-x-auto whitespace-pre leading-relaxed">
                {markdownReport}
              </div>
            </div>
          )}
        </div>

        {/* Modal Footer */}
        <div className="p-4 border-t border-gray-800/80 bg-gray-900/60 flex items-center justify-between">
          <div className="flex items-center gap-2 text-xs text-gray-400">
            <Terminal className="w-3.5 h-3.5 text-gray-500" />
            <span>Audit UUID: {audit.id}</span>
          </div>
          <button
            onClick={onClose}
            className="px-4 py-2 rounded-xl bg-gray-800 hover:bg-gray-700 text-white text-xs font-semibold transition-colors"
          >
            Close
          </button>
        </div>
      </div>
    </div>
  );
};


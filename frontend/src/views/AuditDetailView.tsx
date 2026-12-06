import React, { useState } from 'react';
import {
  ArrowLeft,
  GitPullRequest,
  GitCommit,
  GitBranch,
  ExternalLink,
  Shield,
  Layers,
  FileCode,
  AlertTriangle,
  FileText,
  Copy,
  Check,
  CheckCircle2,
  Sparkles,
} from 'lucide-react';
import confetti from 'canvas-confetti';
import { AuditRecordDetail } from '../types/audit';
import { BlastRadiusGraph } from '../components/BlastRadiusGraph';
import { DiffInspector } from '../components/DiffInspector';
import { RiskRegister } from '../components/RiskRegister';

interface AuditDetailViewProps {
  audit: AuditRecordDetail | null;
  onBack: () => void;
  isLoading: boolean;
}

export const AuditDetailView: React.FC<AuditDetailViewProps> = ({ audit, onBack, isLoading }) => {
  const [activeTab, setActiveTab] = useState<'graph' | 'diff' | 'risks' | 'report'>('graph');
  const [copiedSha, setCopiedSha] = useState(false);
  const [copiedReport, setCopiedReport] = useState(false);

  if (isLoading || !audit) {
    return (
      <div className="py-24 text-center">
        <div className="inline-block animate-spin rounded-full h-8 w-8 border-t-2 border-b-2 border-emerald-500 mb-4"></div>
        <p className="text-slate-500 dark:text-slate-400 text-sm font-medium">
          Loading deep-dive AST audit telemetry...
        </p>
      </div>
    );
  }

  const score = audit.intentMatchScore ?? 0;
  const hasCritical = audit.riskFindings.some((f) => f.severity === 'CRITICAL');

  const getScoreBadge = () => {
    if (audit.intentMatchScore === null) return { text: 'Analyzing Intent', icon: '⚪', color: 'gray' };
    if (score > 85 && !hasCritical) return { text: `${score}% Match - Approved`, icon: '🟢', color: 'emerald' };
    if (score >= 65 && !hasCritical) return { text: `${score}% Match - Review Recommended`, icon: '🟡', color: 'amber' };
    return { text: `${score}% Match - Scope Creep / High Risk`, icon: '🔴', color: 'rose' };
  };

  const badge = getScoreBadge();

  // Identify demo / simulated PR records vs real live webhook PRs
  const DEMO_COMMIT_SHAS = new Set([
    '4b825dc642cb6eb9a060e54bf8d69288fbee4904',
    '8d92b23456789abcdef0123456789abcdef01235',
    '7c92b23456789abcdef0123456789abcdef01234',
    '2a55f89901abcdef1234567890abcdef12345678',
  ]);

  const isFictionalDemoRepo = audit.repositoryName === 'fintech-gateway/payment-processor';

  const isDemoPr =
    Boolean(audit.commitSha && (audit.commitSha.endsWith('simulated') || DEMO_COMMIT_SHAS.has(audit.commitSha))) ||
    isFictionalDemoRepo ||
    audit.id.startsWith('sim-') ||
    audit.id.startsWith('audit-demo-');

  // Prevent 404 on GitHub: Demo/simulated PRs are generated locally for simulation testing.
  // Real PRs created on GitHub route directly to /pull/{number}.
  const targetRepo =
    !isFictionalDemoRepo && audit.repositoryName && audit.repositoryName.includes('/')
      ? audit.repositoryName
      : 'Tejaswaingade/AgentTrace';

  const githubPrUrl = isDemoPr
    ? `https://github.com/${targetRepo}/pulls`
    : `https://github.com/${targetRepo}/pull/${audit.pullRequestNumber}`;

  // Parse out clean bullet points, splitting both actual newlines and literal '\n' characters
  const summaryBullets = audit.auditSummary
    ? audit.auditSummary
        .split(/\r?\n|\\n/)
        .map((l) => l.replace(/^[•\s*-]+/, '').trim())
        .filter(Boolean)
    : [];

  const triggerCelebrate = () => {
    confetti({
      particleCount: 50,
      spread: 70,
      origin: { y: 0.25 },
      colors: ['#10B981', '#06B6D4', '#F59E0B'],
    });
  };

  const markdownReport = `<!-- agenttrace-pr-audit -->
## 🛡️ AgentTrace Audit Report

**Intent Match Score:** \`[${score}%]\` ${badge.icon}
**Status:** ${score >= 85 && !hasCritical ? 'Approved' : 'Action Required'}

### 📋 Executive Summary
${
  summaryBullets.length > 0
    ? summaryBullets.map((b) => `- ${b}`).join('\n')
    : '- Automated AST scan completed.'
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
            }`
        )
        .join('\n')
    : '- None. No architectural violations flagged.'
}

---
*Generated automatically by AgentTrace AI Integrity Gate.*`;

  const copyReportToClipboard = () => {
    navigator.clipboard.writeText(markdownReport);
    setCopiedReport(true);
    triggerCelebrate();
    setTimeout(() => setCopiedReport(false), 2000);
  };

  return (
    <div className="space-y-6 animate-fade-in pb-12">
      {/* Top Breadcrumb & Actions */}
      <div className="flex items-center justify-between">
        <button
          onClick={onBack}
          className="flex items-center gap-2 text-xs font-bold text-slate-500 hover:text-slate-900 dark:text-slate-400 dark:hover:text-white transition-colors cursor-pointer"
        >
          <ArrowLeft className="w-4 h-4" />
          <span>Back to All PR Audits</span>
        </button>

        <div className="flex items-center gap-2">
          {score >= 85 && (
            <button
              onClick={triggerCelebrate}
              className="flex items-center gap-1.5 px-3 py-1.5 rounded-xl bg-emerald-500/10 text-emerald-600 dark:text-emerald-400 border border-emerald-500/20 text-xs font-bold hover:bg-emerald-500/20 transition-all shadow-sm cursor-pointer"
            >
              <Sparkles className="w-3.5 h-3.5" />
              <span>Gate Passed</span>
            </button>
          )}

          <a
            href={githubPrUrl}
            target="_blank"
            rel="noopener noreferrer"
            title={
              isDemoPr
                ? `Demo PR #${audit.pullRequestNumber} (not yet on GitHub). Opens ${targetRepo} Pull Requests on GitHub`
                : `View PR #${audit.pullRequestNumber} on GitHub`
            }
            className="flex items-center gap-1.5 px-3 py-1.5 rounded-xl bg-white dark:bg-slate-800 border border-slate-200 dark:border-slate-700 hover:bg-slate-100 dark:hover:bg-slate-700 text-xs font-bold text-slate-700 dark:text-slate-200 transition-colors shadow-sm"
          >
            <span>{isDemoPr ? 'View Repo PRs' : 'View on GitHub'}</span>
            <ExternalLink className="w-3.5 h-3.5 text-slate-400" />
          </a>
        </div>
      </div>

      {/* Header Card */}
      <div className="p-6 rounded-2xl glass-panel border border-slate-200/90 dark:border-slate-800/90 shadow-xl space-y-5 transition-colors">
        <div className="flex flex-col lg:flex-row lg:items-center justify-between gap-5">
          <div className="space-y-2.5">
            <div className="flex items-center gap-2 flex-wrap text-xs">
              <span className="inline-flex items-center gap-1 font-mono font-bold text-emerald-700 dark:text-emerald-400 bg-emerald-500/10 border border-emerald-500/20 px-2.5 py-0.5 rounded-lg shadow-sm">
                <GitPullRequest className="w-3.5 h-3.5" />
                {audit.repositoryName} #{audit.pullRequestNumber}
              </span>

              {isDemoPr && (
                <span
                  className="inline-flex items-center gap-1 font-sans text-[11px] font-bold text-amber-700 dark:text-amber-400 bg-amber-500/10 border border-amber-500/20 px-2.5 py-0.5 rounded-lg shadow-sm"
                  title="This is a seeded demo audit record for simulation testing. Real PRs arrive live via GitHub Webhooks."
                >
                  Demo Simulation Telemetry
                </span>
              )}

              <span className="inline-flex items-center gap-1 font-mono text-slate-600 dark:text-slate-400 bg-slate-100 dark:bg-slate-800 px-2 py-0.5 rounded-lg">
                <GitBranch className="w-3 h-3 text-slate-400" />
                main
              </span>

              <button
                onClick={() => {
                  navigator.clipboard.writeText(audit.commitSha);
                  setCopiedSha(true);
                  setTimeout(() => setCopiedSha(false), 2000);
                }}
                className="inline-flex items-center gap-1 font-mono text-slate-600 dark:text-slate-400 bg-slate-100 dark:bg-slate-800 hover:bg-slate-200 dark:hover:bg-slate-700 px-2 py-0.5 rounded-lg transition-colors cursor-pointer"
                title="Copy Commit SHA"
              >
                <GitCommit className="w-3 h-3" />
                <span>{audit.commitSha.substring(0, 8)}</span>
                {copiedSha ? (
                  <Check className="w-3 h-3 text-emerald-500" />
                ) : (
                  <Copy className="w-3 h-3 opacity-60" />
                )}
              </button>
            </div>

            <h1 className="text-xl sm:text-2xl font-black text-slate-900 dark:text-white tracking-tight">
              {audit.prTitle}
            </h1>

            {audit.prDescription && (
              <p className="text-xs text-slate-600 dark:text-slate-300 max-w-3xl leading-relaxed">
                {audit.prDescription}
              </p>
            )}
          </div>

          {/* Large Intent Score Pill with Radial Indicator */}
          <div className="shrink-0 flex items-center lg:flex-col lg:items-end gap-2">
            <div
              className={`px-4 py-2.5 rounded-2xl border flex items-center gap-2.5 text-sm font-black tracking-tight shadow-sm ${
                badge.color === 'emerald'
                  ? 'bg-emerald-500/10 text-emerald-600 dark:text-emerald-400 border-emerald-500/30'
                  : badge.color === 'amber'
                  ? 'bg-amber-500/10 text-amber-600 dark:text-amber-400 border-amber-500/30'
                  : 'bg-rose-500/10 text-rose-600 dark:text-rose-400 border-rose-500/30'
              }`}
            >
              <span className="text-base">{badge.icon}</span>
              <span>{badge.text}</span>
            </div>
            <span className="text-[11px] text-slate-500 dark:text-slate-400 font-medium">
              Verified via JavaParser AST & Semantic Intent Gate
            </span>
          </div>
        </div>

        {/* Executive AI Summary Card */}
        {summaryBullets.length > 0 && (
          <div className="p-4 rounded-xl bg-slate-50 dark:bg-slate-900/80 border border-slate-200 dark:border-slate-800 space-y-2">
            <div className="flex items-center gap-2 text-xs font-bold text-slate-700 dark:text-slate-300 uppercase tracking-wider">
              <Shield className="w-4 h-4 text-emerald-500" />
              <span>Executive AI Audit Summary</span>
            </div>
            <div className="space-y-1.5 text-xs text-slate-600 dark:text-slate-300 pl-1 leading-relaxed">
              {summaryBullets.map((bullet, i) => (
                <div key={i} className="flex items-start gap-2">
                  <span className="text-emerald-500 font-bold">•</span>
                  <span>{bullet}</span>
                </div>
              ))}
            </div>
          </div>
        )}

        {/* Tab Navigation */}
        <div className="pt-2 flex items-center gap-2 border-t border-slate-200 dark:border-slate-800 overflow-x-auto">
          <button
            onClick={() => setActiveTab('graph')}
            className={`flex items-center gap-2 px-4 py-2 rounded-xl text-xs font-bold transition-all shrink-0 cursor-pointer ${
              activeTab === 'graph'
                ? 'bg-emerald-600 text-white shadow-md shadow-emerald-600/30'
                : 'text-slate-600 dark:text-slate-400 hover:text-slate-900 dark:hover:text-white hover:bg-slate-100 dark:hover:bg-slate-800'
            }`}
          >
            <Layers className="w-4 h-4" />
            <span>Structural Blast Radius ({audit.classModifications.length})</span>
          </button>

          <button
            onClick={() => setActiveTab('diff')}
            className={`flex items-center gap-2 px-4 py-2 rounded-xl text-xs font-bold transition-all shrink-0 cursor-pointer ${
              activeTab === 'diff'
                ? 'bg-emerald-600 text-white shadow-md shadow-emerald-600/30'
                : 'text-slate-600 dark:text-slate-400 hover:text-slate-900 dark:hover:text-white hover:bg-slate-100 dark:hover:bg-slate-800'
            }`}
          >
            <FileCode className="w-4 h-4" />
            <span>Diff & Hallucination Inspector</span>
          </button>

          <button
            onClick={() => setActiveTab('risks')}
            className={`flex items-center gap-2 px-4 py-2 rounded-xl text-xs font-bold transition-all shrink-0 cursor-pointer ${
              activeTab === 'risks'
                ? 'bg-emerald-600 text-white shadow-md shadow-emerald-600/30'
                : 'text-slate-600 dark:text-slate-400 hover:text-slate-900 dark:hover:text-white hover:bg-slate-100 dark:hover:bg-slate-800'
            }`}
          >
            <AlertTriangle className="w-4 h-4" />
            <span>Risk & Regression Register ({audit.riskFindings.length})</span>
          </button>

          <button
            onClick={() => setActiveTab('report')}
            className={`flex items-center gap-2 px-4 py-2 rounded-xl text-xs font-bold transition-all shrink-0 cursor-pointer ${
              activeTab === 'report'
                ? 'bg-emerald-600 text-white shadow-md shadow-emerald-600/30'
                : 'text-slate-600 dark:text-slate-400 hover:text-slate-900 dark:hover:text-white hover:bg-slate-100 dark:hover:bg-slate-800'
            }`}
          >
            <FileText className="w-4 h-4" />
            <span>Bot Markdown Report</span>
          </button>
        </div>
      </div>

      {/* Tab Panels */}
      <div>
        {activeTab === 'graph' && (
          <BlastRadiusGraph modifications={audit.classModifications} />
        )}

        {activeTab === 'diff' && (
          <DiffInspector
            modifications={audit.classModifications}
            riskFindings={audit.riskFindings}
          />
        )}

        {activeTab === 'risks' && (
          <RiskRegister findings={audit.riskFindings} />
        )}

        {activeTab === 'report' && (
          <div className="space-y-3">
            <div className="flex justify-end">
              <button
                onClick={copyReportToClipboard}
                className="flex items-center gap-1.5 px-3.5 py-1.5 rounded-xl bg-emerald-600 hover:bg-emerald-500 text-white text-xs font-bold shadow-md shadow-emerald-500/20 transition-all cursor-pointer"
              >
                {copiedReport ? <CheckCircle2 className="w-4 h-4" /> : <Copy className="w-4 h-4" />}
                <span>{copiedReport ? 'Report Copied to Clipboard!' : 'Copy Markdown Report'}</span>
              </button>
            </div>
            <div className="rounded-2xl bg-white dark:bg-[#0B0F19] p-6 border border-slate-200 dark:border-slate-800 font-mono text-xs text-slate-800 dark:text-slate-200 overflow-x-auto whitespace-pre leading-relaxed shadow-xl">
              {markdownReport}
            </div>
          </div>
        )}
      </div>
    </div>
  );
};

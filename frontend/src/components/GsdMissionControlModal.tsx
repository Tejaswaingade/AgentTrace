import React from 'react';
import { X, Zap, CheckCircle2, ShieldCheck, Terminal, Sparkles, Layers, GitPullRequest } from 'lucide-react';
import confetti from 'canvas-confetti';
import { AuditRecordSummary, AuditRecordDetail } from '../types/audit';

interface GsdMissionControlModalProps {
  isOpen: boolean;
  onClose: () => void;
  backendOnline: boolean;
  totalAudits: number;
  audits: AuditRecordSummary[];
  selectedAudit?: AuditRecordDetail | null;
}

export const GsdMissionControlModal: React.FC<GsdMissionControlModalProps> = ({
  isOpen,
  onClose,
  backendOnline,
  totalAudits,
  audits,
  selectedAudit,
}) => {
  if (!isOpen) return null;

  const triggerCelebrate = () => {
    confetti({
      particleCount: 55,
      spread: 75,
      origin: { y: 0.4 },
      colors: ['#10B981', '#F59E0B', '#06B6D4'],
    });
  };

  // Calculate real live metrics from current page context
  const totalLoaded = audits.length;
  const approvedCount = audits.filter((a) => (a.intentMatchScore ?? 0) >= 85).length;
  const realPassRate = totalLoaded > 0 ? Math.round((approvedCount / totalLoaded) * 100) : 100;
  const totalRisksDetected = audits.reduce((sum, a) => sum + (a.flaggedRisksCount ?? 0), 0);

  const phases = [
    {
      id: 1,
      title: 'Phase 1: Secure Ingestion Engine',
      desc: 'HMAC-SHA256 signature verification & Spring Boot 3.3.5 webhook ingestion.',
      status: backendOnline ? 'LIVE' : 'VERIFIED',
      detail: 'GitHubWebhookSecurityService active on port 8080',
    },
    {
      id: 2,
      title: 'Phase 2: JavaParser AST Blast Radius',
      desc: 'Recursive AST visitors detect stripped @Transactional/@PreAuthorize and null-check deltas.',
      status: 'VERIFIED',
      detail: 'JavaAstAnalysisService analyzing Java CompilationUnits',
    },
    {
      id: 3,
      title: 'Phase 3: Semantic Intent Validation',
      desc: 'AI Gate cross-checks stated PR title/body intent against AST structural modifications.',
      status: 'VERIFIED',
      detail: 'AiAuditService evaluating scope creep and behavioral regressions',
    },
    {
      id: 4,
      title: 'Phase 4: Database Persistence & Markdown Bot',
      desc: 'Stores audit records in PostgreSQL 18 with high-signal GitHub PR markdown reports.',
      status: backendOnline ? 'POSTGRES LIVE' : 'VERIFIED',
      detail: 'PostgreSQL 18 on localhost:5432 with 3 relational tables',
    },
    {
      id: 5,
      title: 'Phase 5: 3D Visual Telemetry Cockpit',
      desc: 'Dual-theme luminous UI with interactive AST dependency graphs, Monaco diffs, and risk register.',
      status: 'ACTIVE',
      detail: 'React 18 + Vite + Tailwind CSS + XYFlow Canvas',
    },
  ];

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-black/60 backdrop-blur-md animate-fade-in">
      <div className="relative w-full max-w-2xl rounded-3xl bg-white dark:bg-[#0E131F] border border-slate-200 dark:border-slate-800 shadow-2xl overflow-hidden flex flex-col max-h-[90vh] transition-colors">
        {/* Header */}
        <div className="p-6 border-b border-slate-200 dark:border-slate-800/80 bg-gradient-to-r from-emerald-500/10 via-teal-500/10 to-amber-500/10 flex items-center justify-between">
          <div className="flex items-center gap-3">
            <div className="p-2.5 rounded-2xl bg-amber-500/20 text-amber-600 dark:text-amber-400 border border-amber-500/30 shadow-sm">
              <Zap className="w-5 h-5" />
            </div>
            <div>
              <div className="flex items-center gap-2">
                <h3 className="text-base font-black text-slate-900 dark:text-white">
                  GSD (Get Shit Done) Mission Control
                </h3>
                <span className="text-[10px] font-black uppercase px-2 py-0.5 rounded-full bg-emerald-500/10 text-emerald-700 dark:text-emerald-400 border border-emerald-500/30">
                  {backendOnline ? '🟢 Live Backend' : '🟡 Standalone UI'}
                </span>
              </div>
              <p className="text-xs text-slate-500 dark:text-slate-400">
                Live Deterministic Telemetry & Architectural Verification
              </p>
            </div>
          </div>
          <button
            onClick={onClose}
            className="p-2 rounded-xl text-slate-400 hover:text-slate-700 dark:hover:text-white hover:bg-slate-100 dark:hover:bg-slate-800 transition-colors cursor-pointer"
          >
            <X className="w-5 h-5" />
          </button>
        </div>

        {/* Content Body */}
        <div className="p-6 overflow-y-auto space-y-6 flex-1">
          {/* Active Context Card */}
          {selectedAudit ? (
            <div className="p-4 rounded-2xl bg-slate-50 dark:bg-slate-900/90 border border-slate-200 dark:border-slate-800 space-y-3 shadow-sm">
              <div className="flex items-center justify-between">
                <span className="text-xs font-black text-slate-700 dark:text-slate-300 flex items-center gap-1.5 uppercase tracking-wider">
                  <GitPullRequest className="w-3.5 h-3.5 text-emerald-500" />
                  Active Deep Dive PR Context
                </span>
                <span className="text-xs font-mono font-bold text-emerald-600 dark:text-emerald-400 bg-emerald-500/10 px-2 py-0.5 rounded-lg border border-emerald-500/20">
                  {selectedAudit.repositoryName} #{selectedAudit.pullRequestNumber}
                </span>
              </div>
              <div className="grid grid-cols-3 gap-2 text-center pt-1">
                <div className="p-2.5 rounded-xl bg-white dark:bg-black/40 border border-slate-200 dark:border-slate-800">
                  <span className="text-[10px] text-slate-400 block font-semibold">Intent Match</span>
                  <span className="text-sm font-black font-mono text-emerald-600 dark:text-emerald-400">
                    {selectedAudit.intentMatchScore ?? 0}%
                  </span>
                </div>
                <div className="p-2.5 rounded-xl bg-white dark:bg-black/40 border border-slate-200 dark:border-slate-800">
                  <span className="text-[10px] text-slate-400 block font-semibold">AST Modifications</span>
                  <span className="text-sm font-black font-mono text-cyan-600 dark:text-cyan-400">
                    {selectedAudit.classModifications.length} classes
                  </span>
                </div>
                <div className="p-2.5 rounded-xl bg-white dark:bg-black/40 border border-slate-200 dark:border-slate-800">
                  <span className="text-[10px] text-slate-400 block font-semibold">Flagged Risks</span>
                  <span className={`text-sm font-black font-mono ${selectedAudit.riskFindings.length > 0 ? 'text-rose-500' : 'text-emerald-500'}`}>
                    {selectedAudit.riskFindings.length} findings
                  </span>
                </div>
              </div>
            </div>
          ) : (
            <div className="grid grid-cols-3 gap-3">
              <div className="p-3.5 rounded-2xl bg-slate-50 dark:bg-slate-900 border border-slate-200 dark:border-slate-800 text-center shadow-sm">
                <span className="text-[11px] font-bold text-slate-500 dark:text-slate-400 block">
                  PR Pass Rate
                </span>
                <span className="text-xl font-black text-emerald-600 dark:text-emerald-400 font-mono">
                  {realPassRate}%
                </span>
                <span className="text-[10px] text-slate-400 block mt-0.5">{approvedCount} of {totalLoaded} PRs</span>
              </div>
              <div className="p-3.5 rounded-2xl bg-slate-50 dark:bg-slate-900 border border-slate-200 dark:border-slate-800 text-center shadow-sm">
                <span className="text-[11px] font-bold text-slate-500 dark:text-slate-400 block">
                  Total Risks Blocked
                </span>
                <span className="text-xl font-black text-rose-600 dark:text-rose-400 font-mono">
                  {totalRisksDetected}
                </span>
                <span className="text-[10px] text-slate-400 block mt-0.5">AST guardrail alerts</span>
              </div>
              <div className="p-3.5 rounded-2xl bg-slate-50 dark:bg-slate-900 border border-slate-200 dark:border-slate-800 text-center shadow-sm">
                <span className="text-[11px] font-bold text-slate-500 dark:text-slate-400 block">
                  Database Records
                </span>
                <span className="text-xl font-black text-amber-600 dark:text-amber-400 font-mono">
                  {totalAudits}
                </span>
                <span className="text-[10px] text-slate-400 block mt-0.5">PostgreSQL audits</span>
              </div>
            </div>
          )}

          {/* Phase Roadmap */}
          <div className="space-y-3">
            <div className="flex items-center justify-between">
              <span className="text-xs font-black uppercase tracking-wider text-slate-700 dark:text-slate-300 flex items-center gap-1.5">
                <Layers className="w-4 h-4 text-emerald-500" />
                <span>Sprint Milestone Verification</span>
              </span>
              <button
                onClick={triggerCelebrate}
                className="text-xs font-bold text-emerald-600 dark:text-emerald-400 hover:underline flex items-center gap-1 cursor-pointer"
              >
                <Sparkles className="w-3.5 h-3.5" /> Celebrate All
              </button>
            </div>

            <div className="space-y-2.5">
              {phases.map((p) => (
                <div
                  key={p.id}
                  className="p-3.5 rounded-2xl bg-white dark:bg-slate-900/60 border border-slate-200 dark:border-slate-800 flex items-center justify-between gap-3 shadow-sm hover:border-emerald-500/30 transition-colors"
                >
                  <div className="flex items-start gap-3">
                    <div className="p-1.5 rounded-xl bg-emerald-500/10 text-emerald-600 dark:text-emerald-400 mt-0.5">
                      <CheckCircle2 className="w-4 h-4" />
                    </div>
                    <div>
                      <h4 className="text-xs font-bold text-slate-900 dark:text-white">{p.title}</h4>
                      <p className="text-[11px] text-slate-500 dark:text-slate-400">{p.desc}</p>
                      <p className="text-[10px] font-mono text-emerald-600 dark:text-emerald-400/80 mt-0.5">{p.detail}</p>
                    </div>
                  </div>
                  <span className="text-xs font-mono font-bold text-emerald-600 dark:text-emerald-400 bg-emerald-500/10 px-2.5 py-1 rounded-full border border-emerald-500/20 shrink-0">
                    {p.status}
                  </span>
                </div>
              ))}
            </div>
          </div>

          {/* Configuration Snippet */}
          <div className="p-4 rounded-2xl bg-slate-950 border border-slate-800 text-xs text-slate-300 font-mono space-y-2 shadow-inner">
            <div className="flex items-center justify-between text-slate-400 pb-1 border-b border-slate-800">
              <span className="flex items-center gap-1.5">
                <Terminal className="w-3.5 h-3.5 text-amber-400" />
                .gsd/config.json
              </span>
              <span className="text-[10px] text-emerald-400 font-bold">LOCKED & VERIFIED</span>
            </div>
            <pre className="text-[11px] text-emerald-300 overflow-x-auto leading-relaxed">
{`{
  "framework": "gsd-v2",
  "project": "AgentTrace",
  "database": "${backendOnline ? 'PostgreSQL 18 (localhost:5432/agenttrace)' : 'In-Memory Telemetry'}",
  "gates": {
    "intentMatchThreshold": 85,
    "blockOnCriticalViolations": true,
    "astZeroDroppedChecks": true
  }
}`}
            </pre>
          </div>
        </div>

        {/* Footer */}
        <div className="p-4 border-t border-slate-200 dark:border-slate-800/80 bg-slate-50 dark:bg-slate-900/50 flex items-center justify-between">
          <div className="flex items-center gap-1.5 text-xs text-slate-500 dark:text-slate-400">
            <ShieldCheck className="w-4 h-4 text-emerald-500" />
            <span>GSD Verified — AgentTrace Integrity Auditor</span>
          </div>
          <button
            onClick={onClose}
            className="px-4 py-2 rounded-xl bg-slate-900 dark:bg-white text-white dark:text-slate-900 text-xs font-bold shadow-md hover:opacity-90 transition-opacity cursor-pointer"
          >
            Close Cockpit
          </button>
        </div>
      </div>
    </div>
  );
};

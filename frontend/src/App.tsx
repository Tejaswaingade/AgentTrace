import React, { useState, useEffect } from 'react';
import { Navbar } from './components/Navbar';
import { KpiCards } from './components/KpiCards';
import { PrAuditsList } from './views/PrAuditsList';
import { AuditDetailView } from './views/AuditDetailView';
import { SimulateWebhookModal } from './components/SimulateWebhookModal';
import { GsdMissionControlModal } from './components/GsdMissionControlModal';
import { HolographicShield3D } from './components/HolographicShield3D';
import { useAudits } from './hooks/useAudits';
import { useAuditDetail } from './hooks/useAuditDetail';
import { AuditRecordSummary } from './types/audit';
import { ShieldCheck, Zap, Sparkles, Terminal } from 'lucide-react';

export const App: React.FC = () => {
  const [selectedAuditId, setSelectedAuditId] = useState<string | null>(null);
  const [isSimulatorOpen, setIsSimulatorOpen] = useState<boolean>(false);
  const [isGsdModalOpen, setIsGsdModalOpen] = useState<boolean>(false);

  // Theme state: default to Light mode as requested by user ("use light color not always blue or purple")
  const [isDark, setIsDark] = useState<boolean>(() => {
    const saved = localStorage.getItem('agenttrace-theme');
    if (saved) return saved === 'dark';
    return false; // Light mode default for fresh, luminous look
  });

  useEffect(() => {
    const root = document.documentElement;
    if (isDark) {
      root.classList.add('dark');
      localStorage.setItem('agenttrace-theme', 'dark');
    } else {
      root.classList.remove('dark');
      localStorage.setItem('agenttrace-theme', 'light');
    }
  }, [isDark]);

  const toggleTheme = () => {
    setIsDark((prev) => !prev);
  };

  // Custom hook fetching paginated audits with seed capability
  const {
    audits,
    totalElements,
    totalPages,
    currentPage,
    isLoading: isAuditsLoading,
    backendOnline,
    refetch,
    seedDemoData,
    setPage,
    selectedRepo,
    setSelectedRepo,
    repositories,
  } = useAudits(0, 20);

  // Custom hook fetching single audit detail
  const { audit: selectedAudit, isLoading: isDetailLoading } = useAuditDetail(selectedAuditId);

  const handleSelectAudit = (summary: AuditRecordSummary) => {
    setSelectedAuditId(summary.id);
    window.scrollTo({ top: 0, behavior: 'smooth' });
  };

  const handleBack = () => {
    setSelectedAuditId(null);
  };

  // Calculate high-level compliance score
  const avgIntentScore =
    audits.length > 0
      ? Math.round(
          audits.reduce((acc, a) => acc + (a.intentMatchScore || 0), 0) / audits.length
        )
      : 94;

  return (
    <div
      className={`min-h-screen flex flex-col font-sans selection:bg-emerald-500 selection:text-white transition-colors duration-200 ${
        isDark
          ? 'bg-[#090D15] text-slate-100 ambient-mesh-dark grid-dots-dark'
          : 'bg-[#FAFBFD] text-slate-800 ambient-mesh-light grid-dots-light'
      }`}
    >
      {/* Top Navigation */}
      <Navbar
        backendOnline={backendOnline}
        onRefresh={refetch}
        onSeedDemo={seedDemoData}
        onOpenGsd={() => setIsGsdModalOpen(true)}
        isLoading={isAuditsLoading}
        onOpenSimulator={() => setIsSimulatorOpen(true)}
        selectedRepo={selectedRepo}
        onSelectRepo={setSelectedRepo}
        repositories={repositories}
        isDark={isDark}
        onToggleTheme={toggleTheme}
      />

      {/* Main Container */}
      <main className="flex-1 max-w-7xl w-full mx-auto px-4 sm:px-6 lg:px-8 py-8">
        {selectedAuditId ? (
          // Single PR Deep Dive Audit Detail View
          <AuditDetailView
            audit={selectedAudit}
            onBack={handleBack}
            isLoading={isDetailLoading}
          />
        ) : (
          // Main Dashboard: Cockpit Hero, KPIs & Paginated Audit Table
          <div className="space-y-8 animate-fade-in">
            {/* 3D Telemetry Hero Cockpit Banner */}
            <div className="rounded-3xl p-6 sm:p-8 glass-panel border border-slate-200/90 dark:border-slate-800/90 shadow-[0_20px_50px_-20px_rgba(0,0,0,0.06)] relative overflow-hidden bg-gradient-to-br from-white/90 via-slate-50/80 to-emerald-50/40 dark:from-[#0E1422]/90 dark:via-[#0A0E18]/80 dark:to-[#061814]/40">
              <div className="flex flex-col lg:flex-row items-center justify-between gap-6 relative z-10">
                {/* Left Telemetry Highlights */}
                <div className="space-y-3.5 max-w-2xl">
                  <div className="flex items-center gap-2 flex-wrap">
                    <button
                      onClick={() => setIsGsdModalOpen(true)}
                      className="inline-flex items-center gap-1.5 px-3 py-1 rounded-full bg-amber-500/10 hover:bg-amber-500/20 text-amber-700 dark:text-amber-400 border border-amber-500/30 text-xs font-black shadow-sm transition-all cursor-pointer"
                    >
                      <Zap className="w-3.5 h-3.5" />
                      <span>GSD Mission Control Active</span>
                    </button>

                    <span className="inline-flex items-center gap-1.5 px-3 py-1 rounded-full bg-emerald-500/10 text-emerald-700 dark:text-emerald-400 border border-emerald-500/30 text-xs font-black shadow-sm">
                      <Sparkles className="w-3.5 h-3.5" />
                      Deterministic AST Gates
                    </span>
                  </div>

                  <h1 className="text-2xl sm:text-3xl font-black text-slate-900 dark:text-white tracking-tight leading-tight">
                    Continuous AI Pull-Request Blast Radius & Integrity Auditor
                  </h1>

                  <p className="text-xs sm:text-sm text-slate-600 dark:text-slate-300 leading-relaxed font-normal">
                    Real-time JavaParser AST verification protects repositories against unrequested scope creep,
                    phantom dependencies, and stripped security annotations (`@Transactional`, `@PreAuthorize`).
                  </p>

                  <div className="pt-2 flex items-center gap-3 flex-wrap">
                    <button
                      onClick={() => setIsGsdModalOpen(true)}
                      className="inline-flex items-center gap-2 px-4 py-2 rounded-xl bg-slate-900 hover:bg-slate-800 dark:bg-white dark:hover:bg-slate-100 text-white dark:text-slate-900 text-xs font-bold shadow-md transition-all cursor-pointer"
                    >
                      <Terminal className="w-3.5 h-3.5" />
                      <span>Open GSD Cockpit</span>
                    </button>

                    <button
                      onClick={seedDemoData}
                      className="inline-flex items-center gap-2 px-4 py-2 rounded-xl bg-white dark:bg-slate-800 hover:bg-slate-50 dark:hover:bg-slate-700 border border-slate-200 dark:border-slate-700 text-slate-700 dark:text-slate-200 text-xs font-bold shadow-sm transition-all cursor-pointer"
                    >
                      <Sparkles className="w-3.5 h-3.5 text-emerald-500" />
                      <span>Reset Demo Telemetry</span>
                    </button>

                    <div className="flex items-center gap-1.5 text-xs font-semibold text-slate-500 dark:text-slate-400 ml-1">
                      <ShieldCheck className="w-4 h-4 text-emerald-500" />
                      <span>Zero Context-Rot Architecture</span>
                    </div>
                  </div>
                </div>

                {/* Right Interactive 3D Holographic Integrity Shield Orb */}
                <div className="shrink-0 flex flex-col items-center justify-center p-3 rounded-2xl bg-slate-100/60 dark:bg-slate-900/40 border border-slate-200/80 dark:border-slate-800/80 shadow-inner">
                  <HolographicShield3D score={avgIntentScore} isDark={isDark} />
                  <span className="text-[11px] font-bold text-slate-500 dark:text-slate-400 -mt-1">
                    3D AST Integrity Shield
                  </span>
                </div>
              </div>
            </div>

            {/* 3D KPI Tilt Cards */}
            <KpiCards audits={audits} />

            {/* Filterable Table */}
            <PrAuditsList
              audits={audits}
              totalElements={totalElements}
              totalPages={totalPages}
              currentPage={currentPage}
              onPageChange={setPage}
              onSelectAudit={handleSelectAudit}
              isLoading={isAuditsLoading}
              onSeedDemo={seedDemoData}
            />
          </div>
        )}
      </main>

      {/* Webhook Simulator Modal */}
      <SimulateWebhookModal
        isOpen={isSimulatorOpen}
        onClose={() => setIsSimulatorOpen(false)}
        onTriggered={refetch}
      />

      {/* GSD Mission Control Cockpit Modal */}
      <GsdMissionControlModal
        isOpen={isGsdModalOpen}
        onClose={() => setIsGsdModalOpen(false)}
      />

      {/* Footer */}
      <footer className="border-t border-slate-200/80 dark:border-slate-800/80 py-6 text-center text-xs text-slate-500 dark:text-slate-400">
        <p>
          AgentTrace AI Pull-Request Blast Radius & Integrity Gate • High-Velocity GSD Architecture
        </p>
      </footer>
    </div>
  );
};

export default App;

import React from 'react';
import {
  Shield,
  RefreshCw,
  PlayCircle,
  GitPullRequest,
  Sun,
  Moon,
  Sparkles,
  Zap,
  Radio,
} from 'lucide-react';
import confetti from 'canvas-confetti';

interface NavbarProps {
  backendOnline: boolean;
  onRefresh: () => void;
  isLoading: boolean;
  onOpenSimulator: () => void;
  onOpenGsd: () => void;
  onOpenWebhookSetup: () => void;
  onSeedDemo: () => void;
  selectedRepo: string;
  onSelectRepo: (repo: string) => void;
  repositories: string[];
  isDark: boolean;
  onToggleTheme: () => void;
}

export const Navbar: React.FC<NavbarProps> = ({
  backendOnline,
  onRefresh,
  isLoading,
  onOpenSimulator,
  onOpenGsd,
  onOpenWebhookSetup,
  onSeedDemo,
  selectedRepo,
  onSelectRepo,
  repositories,
  isDark,
  onToggleTheme,
}) => {
  const triggerSeedWithConfetti = () => {
    confetti({
      particleCount: 45,
      spread: 60,
      origin: { y: 0.15 },
      colors: ['#10B981', '#06B6D4', '#F59E0B'],
    });
    onSeedDemo();
  };

  return (
    <header className="border-b border-slate-200/90 dark:border-slate-800/90 bg-white/95 dark:bg-[#0A0D14]/95 backdrop-blur-md sticky top-0 z-40 w-full transition-colors shadow-sm">
      <div className="max-w-7xl 2xl:max-w-screen-2xl mx-auto px-4 sm:px-6 lg:px-8 h-16 flex items-center justify-between gap-4 w-full">
        {/* Brand & GSD Status */}
        <div className="flex items-center gap-3 shrink-0">
          <div className="h-10 w-10 rounded-2xl bg-gradient-to-tr from-emerald-500 via-teal-500 to-cyan-400 p-[1.5px] shadow-md shadow-emerald-500/20 shrink-0">
            <div className="h-full w-full bg-white dark:bg-[#0F1420] rounded-[14px] flex items-center justify-center">
              <Shield className="h-5 w-5 text-emerald-600 dark:text-emerald-400" />
            </div>
          </div>
          <div>
            <div className="flex items-center gap-2">
              <span className="text-lg font-black tracking-tight text-slate-900 dark:text-white">
                AgentTrace
              </span>
              <span className="text-[10px] font-black uppercase tracking-wider px-2 py-0.5 rounded-full bg-emerald-500/10 text-emerald-700 dark:text-emerald-400 border border-emerald-500/20">
                v1.0 AI Gate
              </span>
              <button
                onClick={onOpenGsd}
                className="hidden md:flex items-center gap-1.5 px-2.5 py-0.5 rounded-full bg-amber-500/10 hover:bg-amber-500/20 text-amber-700 dark:text-amber-400 border border-amber-500/30 text-[10px] font-black transition-all cursor-pointer shadow-sm group shrink-0"
                title="Click to open GSD Mission Control Cockpit"
              >
                <Zap className="w-3 h-3 group-hover:scale-110 transition-transform" />
                <span>GSD Mission Control ⚡</span>
              </button>
            </div>
            <p className="text-xs text-slate-500 dark:text-slate-400 hidden sm:block">
              Pull-Request Blast Radius & Integrity Auditor
            </p>
          </div>
        </div>

        {/* Center / Right controls */}
        <div className="flex items-center gap-2.5 shrink-0 flex-wrap sm:flex-nowrap justify-end">
          {/* Repo Filter */}
          <div className="relative hidden md:block">
            <select
              value={selectedRepo}
              onChange={(e) => onSelectRepo(e.target.value)}
              className="bg-slate-50 dark:bg-slate-900 border border-slate-200 dark:border-slate-800 text-slate-700 dark:text-slate-200 text-xs rounded-xl px-3 py-2 pr-8 appearance-none focus:outline-none focus:ring-1 focus:ring-emerald-500 cursor-pointer shadow-sm transition-colors font-semibold"
            >
              <option value="">All Repositories</option>
              {repositories.map((repo) => (
                <option key={repo} value={repo}>
                  {repo}
                </option>
              ))}
            </select>
            <div className="pointer-events-none absolute inset-y-0 right-0 flex items-center px-2.5 text-slate-400">
              <GitPullRequest className="w-3.5 h-3.5" />
            </div>
          </div>

          {/* Quick Seed Demo PRs Button */}
          <button
            onClick={triggerSeedWithConfetti}
            className="flex items-center gap-1.5 px-3 py-1.5 rounded-xl bg-slate-100 dark:bg-slate-900 hover:bg-slate-200 dark:hover:bg-slate-800 border border-slate-200 dark:border-slate-800 text-slate-700 dark:text-slate-300 text-xs font-bold shadow-sm transition-all shrink-0 cursor-pointer"
            title="Seed rich enterprise PR audits"
          >
            <Sparkles className="w-3.5 h-3.5 text-emerald-500" />
            <span className="hidden sm:inline">Load Demo PRs</span>
          </button>

          {/* Webhook Setup Button */}
          <button
            onClick={onOpenWebhookSetup}
            className="flex items-center gap-1.5 px-3 py-1.5 rounded-xl bg-slate-100 dark:bg-slate-900 hover:bg-slate-200 dark:hover:bg-slate-800 border border-slate-200 dark:border-slate-800 text-slate-700 dark:text-slate-300 text-xs font-bold shadow-sm transition-all shrink-0 cursor-pointer"
            title="Configure GitHub Live Webhook Gateway & Smee relay"
          >
            <Radio className="w-3.5 h-3.5 text-cyan-500 animate-pulse" />
            <span className="hidden sm:inline">Webhook Setup</span>
          </button>

          {/* Backend Status indicator */}
          <div className="hidden sm:flex items-center gap-2 px-2.5 py-1.5 rounded-xl bg-slate-50 dark:bg-slate-900 border border-slate-200 dark:border-slate-800 text-xs text-slate-700 dark:text-slate-300 shadow-sm shrink-0">
            <span className="relative flex h-2.5 w-2.5">
              <span
                className={`animate-ping absolute inline-flex h-full w-full rounded-full opacity-75 ${
                  backendOnline ? 'bg-emerald-400' : 'bg-amber-400'
                }`}
              ></span>
              <span
                className={`relative inline-flex rounded-full h-2.5 w-2.5 ${
                  backendOnline ? 'bg-emerald-500' : 'bg-amber-500'
                }`}
              ></span>
            </span>
            <span className="font-bold">
              {backendOnline ? 'Spring Boot Live' : 'Demo Mode'}
            </span>
          </div>

          {/* Theme Switcher Toggle */}
          <button
            onClick={onToggleTheme}
            className="p-2 rounded-xl bg-slate-100 dark:bg-slate-900 border border-slate-200 dark:border-slate-800 hover:bg-slate-200 dark:hover:bg-slate-800 text-slate-700 dark:text-slate-300 transition-colors shadow-sm shrink-0 cursor-pointer"
            title={isDark ? 'Switch to Light Theme' : 'Switch to Dark Theme'}
          >
            {isDark ? (
              <Sun className="w-4 h-4 text-amber-400 hover:rotate-45 transition-transform" />
            ) : (
              <Moon className="w-4 h-4 text-slate-600 hover:-rotate-12 transition-transform" />
            )}
          </button>

          {/* Refresh Button */}
          <button
            onClick={onRefresh}
            disabled={isLoading}
            className="p-2 rounded-xl bg-slate-100 dark:bg-slate-900 border border-slate-200 dark:border-slate-800 hover:bg-slate-200 dark:hover:bg-slate-800 text-slate-700 dark:text-slate-300 transition-colors disabled:opacity-50 shadow-sm shrink-0 cursor-pointer"
            title="Refresh audits"
          >
            <RefreshCw className={`w-4 h-4 ${isLoading ? 'animate-spin text-emerald-500' : ''}`} />
          </button>

          {/* Simulate Webhook Button */}
          <button
            onClick={onOpenSimulator}
            className="flex items-center gap-1.5 px-3.5 py-2 rounded-xl bg-gradient-to-r from-emerald-600 via-teal-600 to-cyan-600 hover:from-emerald-500 hover:via-teal-500 hover:to-cyan-500 text-white text-xs font-black shadow-md shadow-emerald-500/20 hover:shadow-emerald-500/35 transition-all cursor-pointer shrink-0"
          >
            <PlayCircle className="w-4 h-4" />
            <span className="whitespace-nowrap">Simulate PR</span>
          </button>
        </div>
      </div>
    </header>
  );
};

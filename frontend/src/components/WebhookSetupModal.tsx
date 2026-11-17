import React, { useState, useEffect } from 'react';
import {
  X,
  Copy,
  Check,
  Radio,
  ExternalLink,
  ShieldCheck,
  Terminal,
  Activity,
  Zap,
  Lock,
  Globe,
  RefreshCw,
  Eye,
  EyeOff,
  AlertCircle,
  ArrowRight,
  Workflow,
} from 'lucide-react';
import confetti from 'canvas-confetti';
import { auditApi } from '../api/client';

interface WebhookSetupModalProps {
  isOpen: boolean;
  onClose: () => void;
}

export const WebhookSetupModal: React.FC<WebhookSetupModalProps> = ({ isOpen, onClose }) => {
  const [copiedKey, setCopiedKey] = useState<string | null>(null);
  const [showSecret, setShowSecret] = useState(false);
  const [isPinging, setIsPinging] = useState(false);
  const [pingResult, setPingResult] = useState<Record<string, any> | null>(null);
  const [activeTab, setActiveTab] = useState<'quick' | 'smee' | 'diagnostics' | 'architecture'>('quick');

  const isLocalhost =
    typeof window !== 'undefined' &&
    (window.location.hostname === 'localhost' || window.location.hostname === '127.0.0.1');

  // URL options
  const localBackendUrl = 'http://localhost:8080/api/webhooks/github';
  const productionWebhookUrl =
    import.meta.env.VITE_WEBHOOK_URL || 'https://agenttrace-backend.onrender.com/api/webhooks/github';

  const defaultWebhookUrl = isLocalhost ? localBackendUrl : productionWebhookUrl;

  const webhookSecret =
    import.meta.env.VITE_DEFAULT_WEBHOOK_SECRET || 'agenttrace-development-secret';

  // Smee channel input state
  const [smeeUrl, setSmeeUrl] = useState('https://smee.io/agenttrace-demo');
  const smeeCommand = `npx smee-client --url ${smeeUrl} --target http://localhost:8080/api/webhooks/github`;

  useEffect(() => {
    if (isOpen) {
      handlePing();
    }
  }, [isOpen]);

  if (!isOpen) return null;

  const handleCopy = (key: string, text: string) => {
    navigator.clipboard.writeText(text);
    setCopiedKey(key);
    setTimeout(() => setCopiedKey(null), 2200);
  };

  const handlePing = async () => {
    setIsPinging(true);
    try {
      const data = await auditApi.pingWebhookGateway();
      setPingResult(data);
      if (data.status === 'HEALTHY') {
        confetti({
          particleCount: 25,
          spread: 45,
          origin: { y: 0.3 },
          colors: ['#10B981', '#06B6D4'],
        });
      }
    } catch (e: any) {
      setPingResult({ status: 'ERROR', error: e?.message || 'Connection failed' });
    } finally {
      setIsPinging(false);
    }
  };

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-slate-900/60 backdrop-blur-sm animate-fade-in">
      <div
        className="bg-white dark:bg-[#0E131F] border border-slate-200 dark:border-slate-800 rounded-3xl w-full max-w-2xl max-h-[92vh] flex flex-col shadow-2xl overflow-hidden transition-colors"
        onClick={(e) => e.stopPropagation()}
      >
        {/* Header */}
        <div className="px-6 py-5 border-b border-slate-200 dark:border-slate-800 flex items-center justify-between bg-slate-50/70 dark:bg-slate-900/40">
          <div className="flex items-center gap-3">
            <div className="p-2.5 rounded-2xl bg-gradient-to-tr from-emerald-500/20 to-teal-500/20 border border-emerald-500/30 text-emerald-600 dark:text-emerald-400">
              <Radio className="w-5 h-5 animate-pulse" />
            </div>
            <div>
              <div className="flex items-center gap-2">
                <h2 className="text-base sm:text-lg font-black text-slate-900 dark:text-white">
                  GitHub Webhook Gateway Setup
                </h2>
                <span className="text-[10px] font-black uppercase tracking-wider px-2 py-0.5 rounded-full bg-emerald-500/10 text-emerald-700 dark:text-emerald-400 border border-emerald-500/20">
                  Live Gateway
                </span>
              </div>
              <p className="text-xs text-slate-500 dark:text-slate-400">
                Connect any GitHub repository for real-time PR AST blast-radius auditing
              </p>
            </div>
          </div>
          <button
            onClick={onClose}
            className="p-2 rounded-xl text-slate-400 hover:text-slate-600 dark:hover:text-slate-200 hover:bg-slate-100 dark:hover:bg-slate-800 transition-colors"
          >
            <X className="w-5 h-5" />
          </button>
        </div>

        {/* Tab Navigation */}
        <div className="flex border-b border-slate-200 dark:border-slate-800 bg-slate-50/40 dark:bg-slate-900/20 px-6 pt-3 gap-2 overflow-x-auto">
          <button
            onClick={() => setActiveTab('quick')}
            className={`pb-3 px-3 text-xs font-bold transition-all relative flex items-center gap-1.5 shrink-0 ${
              activeTab === 'quick'
                ? 'text-emerald-600 dark:text-emerald-400 border-b-2 border-emerald-500'
                : 'text-slate-500 dark:text-slate-400 hover:text-slate-700 dark:hover:text-slate-200'
            }`}
          >
            <Globe className="w-3.5 h-3.5" />
            <span>Direct Webhook</span>
          </button>
          <button
            onClick={() => setActiveTab('smee')}
            className={`pb-3 px-3 text-xs font-bold transition-all relative flex items-center gap-1.5 shrink-0 ${
              activeTab === 'smee'
                ? 'text-emerald-600 dark:text-emerald-400 border-b-2 border-emerald-500'
                : 'text-slate-500 dark:text-slate-400 hover:text-slate-700 dark:hover:text-slate-200'
            }`}
          >
            <Terminal className="w-3.5 h-3.5" />
            <span>Local Relay (Smee.io)</span>
            {isLocalhost && (
              <span className="text-[9px] px-1.5 py-0.2 rounded-full bg-emerald-500/20 text-emerald-600 dark:text-emerald-400 font-extrabold uppercase">
                Recommended
              </span>
            )}
          </button>
          <button
            onClick={() => setActiveTab('diagnostics')}
            className={`pb-3 px-3 text-xs font-bold transition-all relative flex items-center gap-1.5 shrink-0 ${
              activeTab === 'diagnostics'
                ? 'text-emerald-600 dark:text-emerald-400 border-b-2 border-emerald-500'
                : 'text-slate-500 dark:text-slate-400 hover:text-slate-700 dark:hover:text-slate-200'
            }`}
          >
            <Activity className="w-3.5 h-3.5" />
            <span>Gateway Health</span>
          </button>
          <button
            onClick={() => setActiveTab('architecture')}
            className={`pb-3 px-3 text-xs font-bold transition-all relative flex items-center gap-1.5 shrink-0 ${
              activeTab === 'architecture'
                ? 'text-emerald-600 dark:text-emerald-400 border-b-2 border-emerald-500'
                : 'text-slate-500 dark:text-slate-400 hover:text-slate-700 dark:hover:text-slate-200'
            }`}
          >
            <Workflow className="w-3.5 h-3.5" />
            <span>How It Works</span>
          </button>
        </div>

        {/* Modal Body */}
        <div className="p-6 overflow-y-auto space-y-5">
          {/* Direct Webhook Tab */}
          {activeTab === 'quick' && (
            <div className="space-y-4">
              {/* Localhost awareness alert */}
              {isLocalhost && (
                <div className="p-3.5 rounded-2xl bg-amber-500/10 border border-amber-500/20 text-xs text-amber-900 dark:text-amber-300 flex items-start gap-3">
                  <AlertCircle className="w-4 h-4 text-amber-600 dark:text-amber-400 shrink-0 mt-0.5" />
                  <div className="space-y-1">
                    <p className="font-bold">
                      Local Development Detected (<code className="font-mono text-[11px] bg-amber-500/15 px-1 rounded">localhost</code>)
                    </p>
                    <p className="text-[11px] text-amber-800 dark:text-amber-300 leading-relaxed">
                      GitHub's servers in the cloud cannot directly connect to <code className="font-mono">localhost</code> on your laptop without public port forwarding.
                      To test live PRs locally, click the <strong>Local Relay (Smee.io)</strong> tab to forward events in 1 command!
                    </p>
                    <button
                      onClick={() => setActiveTab('smee')}
                      className="mt-1 inline-flex items-center gap-1 font-bold text-emerald-600 dark:text-emerald-400 hover:underline text-[11px] cursor-pointer"
                    >
                      <span>Switch to Local Relay Guide</span>
                      <ArrowRight className="w-3 h-3" />
                    </button>
                  </div>
                </div>
              )}

              <div className="p-3.5 rounded-2xl bg-emerald-50/80 dark:bg-emerald-950/20 border border-emerald-500/20 text-xs text-emerald-900 dark:text-emerald-300 flex items-start gap-2.5">
                <ShieldCheck className="w-4 h-4 text-emerald-600 dark:text-emerald-400 shrink-0 mt-0.5" />
                <span>
                  In your GitHub repository, navigate to <strong>Settings → Webhooks → Add webhook</strong> and copy the settings below:
                </span>
              </div>

              {/* Payload URL */}
              <div className="space-y-1.5">
                <label className="text-xs font-bold text-slate-700 dark:text-slate-300 flex items-center justify-between">
                  <span>1. Payload URL</span>
                  <span className="text-[11px] text-slate-500">Destination endpoint</span>
                </label>
                <div className="flex items-center gap-2">
                  <div className="flex-1 px-3 py-2.5 rounded-xl bg-slate-100 dark:bg-slate-900/80 border border-slate-200 dark:border-slate-800 font-mono text-xs text-slate-800 dark:text-slate-200 truncate select-all">
                    {defaultWebhookUrl}
                  </div>
                  <button
                    onClick={() => handleCopy('url', defaultWebhookUrl)}
                    className="flex items-center gap-1.5 px-3.5 py-2.5 rounded-xl bg-slate-900 hover:bg-slate-800 dark:bg-emerald-600 dark:hover:bg-emerald-500 text-white text-xs font-bold transition-all shadow-sm shrink-0 cursor-pointer"
                  >
                    {copiedKey === 'url' ? (
                      <>
                        <Check className="w-3.5 h-3.5 text-emerald-300" />
                        <span>Copied!</span>
                      </>
                    ) : (
                      <>
                        <Copy className="w-3.5 h-3.5" />
                        <span>Copy URL</span>
                      </>
                    )}
                  </button>
                </div>
              </div>

              {/* Content Type */}
              <div className="space-y-1.5">
                <label className="text-xs font-bold text-slate-700 dark:text-slate-300 flex items-center justify-between">
                  <span>2. Content type</span>
                  <span className="text-[11px] text-slate-500">Must be JSON</span>
                </label>
                <div className="flex items-center gap-2">
                  <div className="flex-1 px-3 py-2.5 rounded-xl bg-slate-100 dark:bg-slate-900/80 border border-slate-200 dark:border-slate-800 font-mono text-xs text-slate-800 dark:text-slate-200">
                    application/json
                  </div>
                  <button
                    onClick={() => handleCopy('content-type', 'application/json')}
                    className="flex items-center gap-1.5 px-3.5 py-2.5 rounded-xl bg-slate-200 hover:bg-slate-300 dark:bg-slate-800 dark:hover:bg-slate-700 text-slate-700 dark:text-slate-200 text-xs font-bold transition-all shrink-0 cursor-pointer"
                  >
                    {copiedKey === 'content-type' ? (
                      <>
                        <Check className="w-3.5 h-3.5 text-emerald-500" />
                        <span>Copied!</span>
                      </>
                    ) : (
                      <>
                        <Copy className="w-3.5 h-3.5" />
                        <span>Copy</span>
                      </>
                    )}
                  </button>
                </div>
              </div>

              {/* Secret */}
              <div className="space-y-1.5">
                <label className="text-xs font-bold text-slate-700 dark:text-slate-300 flex items-center justify-between">
                  <span className="flex items-center gap-1.5">
                    <Lock className="w-3.5 h-3.5 text-amber-500" />
                    <span>3. Webhook Secret</span>
                  </span>
                  <span className="text-[11px] text-slate-500">Used for HMAC-SHA256 signature</span>
                </label>
                <div className="flex items-center gap-2">
                  <div className="flex-1 px-3 py-2.5 rounded-xl bg-slate-100 dark:bg-slate-900/80 border border-slate-200 dark:border-slate-800 font-mono text-xs text-slate-800 dark:text-slate-200 flex items-center justify-between">
                    <span>
                      {showSecret ? webhookSecret : '••••••••••••••••••••••••••••'}
                    </span>
                    <button
                      type="button"
                      onClick={() => setShowSecret(!showSecret)}
                      className="text-slate-400 hover:text-slate-600 dark:hover:text-slate-200 p-1"
                    >
                      {showSecret ? <EyeOff className="w-3.5 h-3.5" /> : <Eye className="w-3.5 h-3.5" />}
                    </button>
                  </div>
                  <button
                    onClick={() => handleCopy('secret', webhookSecret)}
                    className="flex items-center gap-1.5 px-3.5 py-2.5 rounded-xl bg-slate-200 hover:bg-slate-300 dark:bg-slate-800 dark:hover:bg-slate-700 text-slate-700 dark:text-slate-200 text-xs font-bold transition-all shrink-0 cursor-pointer"
                  >
                    {copiedKey === 'secret' ? (
                      <>
                        <Check className="w-3.5 h-3.5 text-emerald-500" />
                        <span>Copied!</span>
                      </>
                    ) : (
                      <>
                        <Copy className="w-3.5 h-3.5" />
                        <span>Copy Secret</span>
                      </>
                    )}
                  </button>
                </div>
              </div>

              {/* Event selection guide */}
              <div className="p-4 rounded-2xl bg-slate-50 dark:bg-slate-900/60 border border-slate-200 dark:border-slate-800 space-y-2">
                <div className="text-xs font-bold text-slate-800 dark:text-slate-200 flex items-center gap-1.5">
                  <Zap className="w-3.5 h-3.5 text-emerald-500" />
                  <span>4. Which events would you like to trigger this webhook?</span>
                </div>
                <div className="space-y-1.5 pl-5 text-xs text-slate-600 dark:text-slate-400">
                  <p>
                    Select: <strong>Let me select individual events</strong>
                  </p>
                  <div className="inline-flex items-center gap-2 px-2.5 py-1 rounded-lg bg-emerald-500/10 text-emerald-700 dark:text-emerald-400 font-semibold border border-emerald-500/20">
                    <Check className="w-3.5 h-3.5" />
                    <span>Pull requests (checked)</span>
                  </div>
                  <p className="text-[11px] text-slate-500 dark:text-slate-500 pt-1">
                    Uncheck all other events (Pushes, Releases, etc.) to conserve bandwidth.
                  </p>
                </div>
              </div>
            </div>
          )}

          {/* Smee.io Local Relay Tab */}
          {activeTab === 'smee' && (
            <div className="space-y-4 text-xs">
              <div className="p-3.5 rounded-2xl bg-cyan-50/80 dark:bg-cyan-950/20 border border-cyan-500/20 text-cyan-900 dark:text-cyan-300 flex items-start gap-2.5">
                <Terminal className="w-4 h-4 text-cyan-600 dark:text-cyan-400 shrink-0 mt-0.5" />
                <span>
                  Testing locally on <code>localhost:8080</code> without a public IP or router port forwarding? Use <strong>Smee.io</strong> to relay GitHub webhook payloads directly to your machine!
                </span>
              </div>

              <div className="space-y-3">
                <div className="p-3.5 rounded-xl border border-slate-200 dark:border-slate-800 bg-slate-50 dark:bg-slate-900/40 space-y-2">
                  <span className="font-bold text-slate-900 dark:text-white flex items-center gap-1.5">
                    Step 1: Your Smee Relay Channel
                  </span>
                  <p className="text-slate-600 dark:text-slate-400">
                    Open{' '}
                    <a
                      href="https://smee.io"
                      target="_blank"
                      rel="noopener noreferrer"
                      className="text-emerald-600 dark:text-emerald-400 underline font-semibold inline-flex items-center gap-0.5"
                    >
                      smee.io <ExternalLink className="w-3 h-3" />
                    </a>{' '}
                    and click <strong>"Start a new channel"</strong>, or customize your channel URL below:
                  </p>
                  <div className="flex items-center gap-2">
                    <input
                      type="text"
                      value={smeeUrl}
                      onChange={(e) => setSmeeUrl(e.target.value)}
                      placeholder="https://smee.io/your-channel-id"
                      className="flex-1 px-3 py-2 rounded-lg bg-white dark:bg-slate-900 border border-slate-200 dark:border-slate-800 font-mono text-xs text-slate-800 dark:text-slate-200 focus:outline-none focus:ring-1 focus:ring-emerald-500"
                    />
                    <button
                      onClick={() => handleCopy('smee-url', smeeUrl)}
                      className="px-3 py-2 rounded-lg bg-slate-200 hover:bg-slate-300 dark:bg-slate-800 dark:hover:bg-slate-700 text-slate-700 dark:text-slate-200 font-bold transition-colors cursor-pointer"
                    >
                      {copiedKey === 'smee-url' ? 'Copied!' : 'Copy URL'}
                    </button>
                  </div>
                </div>

                <div className="p-3.5 rounded-xl border border-slate-200 dark:border-slate-800 bg-slate-50 dark:bg-slate-900/40 space-y-2">
                  <span className="font-bold text-slate-900 dark:text-white flex items-center gap-1.5">
                    Step 2: Start Smee Client in Terminal
                  </span>
                  <p className="text-slate-600 dark:text-slate-400">
                    Run this command in any terminal to forward events to AgentTrace backend:
                  </p>
                  <div className="flex items-center gap-2">
                    <pre className="flex-1 p-2.5 rounded-lg bg-slate-900 text-emerald-400 font-mono text-[11px] overflow-x-auto select-all">
                      {smeeCommand}
                    </pre>
                    <button
                      onClick={() => handleCopy('smee-cmd', smeeCommand)}
                      className="p-2.5 rounded-lg bg-slate-200 hover:bg-slate-300 dark:bg-slate-800 dark:hover:bg-slate-700 text-slate-700 dark:text-slate-200 transition-colors shrink-0 cursor-pointer"
                      title="Copy terminal command"
                    >
                      {copiedKey === 'smee-cmd' ? (
                        <Check className="w-4 h-4 text-emerald-500" />
                      ) : (
                        <Copy className="w-4 h-4" />
                      )}
                    </button>
                  </div>
                </div>

                <div className="p-3.5 rounded-xl border border-slate-200 dark:border-slate-800 bg-slate-50 dark:bg-slate-900/40 space-y-1.5">
                  <span className="font-bold text-slate-900 dark:text-white flex items-center gap-1.5">
                    Step 3: Paste Smee URL into GitHub Webhook Settings
                  </span>
                  <p className="text-slate-600 dark:text-slate-400">
                    In your GitHub repo settings, paste the Smee URL as the <strong>Payload URL</strong> with Secret <code className="font-mono bg-slate-100 dark:bg-slate-800 px-1 py-0.5 rounded">{webhookSecret}</code>.
                    Whenever you open or update a PR, it will instantly arrive in AgentTrace!
                  </p>
                </div>
              </div>
            </div>
          )}

          {/* Gateway Diagnostics Tab */}
          {activeTab === 'diagnostics' && (
            <div className="space-y-4">
              <div className="flex items-center justify-between">
                <div>
                  <h4 className="text-xs font-bold text-slate-900 dark:text-white">
                    Live Webhook Gateway Diagnostics
                  </h4>
                  <p className="text-[11px] text-slate-500">
                    Probes <code>GET /api/webhooks/github/ping</code> endpoint
                  </p>
                </div>
                <button
                  onClick={handlePing}
                  disabled={isPinging}
                  className="flex items-center gap-1.5 px-3 py-1.5 rounded-xl bg-slate-100 hover:bg-slate-200 dark:bg-slate-800 dark:hover:bg-slate-700 text-slate-700 dark:text-slate-200 text-xs font-bold transition-all disabled:opacity-50 cursor-pointer"
                >
                  <RefreshCw className={`w-3.5 h-3.5 ${isPinging ? 'animate-spin text-emerald-500' : ''}`} />
                  <span>{isPinging ? 'Pinging...' : 'Probe Gateway'}</span>
                </button>
              </div>

              {pingResult ? (
                <div className="p-4 rounded-2xl bg-slate-50 dark:bg-slate-900/80 border border-slate-200 dark:border-slate-800 space-y-3 font-mono text-xs">
                  <div className="flex items-center justify-between pb-2 border-b border-slate-200 dark:border-slate-800">
                    <span className="text-slate-500">Gateway Status:</span>
                    <span
                      className={`font-black px-2 py-0.5 rounded-md ${
                        pingResult.status === 'HEALTHY'
                          ? 'bg-emerald-500/20 text-emerald-600 dark:text-emerald-400'
                          : 'bg-amber-500/20 text-amber-600 dark:text-amber-400'
                      }`}
                    >
                      {pingResult.status || 'OFFLINE'}
                    </span>
                  </div>

                  <div className="flex items-center justify-between">
                    <span className="text-slate-500">Gateway Identity:</span>
                    <span className="text-slate-800 dark:text-slate-200 font-semibold">
                      {pingResult.gateway || 'AgentTrace Ingress Gateway'}
                    </span>
                  </div>

                  <div className="flex items-center justify-between">
                    <span className="text-slate-500">Service Uptime:</span>
                    <span className="text-slate-800 dark:text-slate-200">
                      {pingResult.uptimeSeconds != null ? `${pingResult.uptimeSeconds} seconds` : 'N/A'}
                    </span>
                  </div>

                  <div className="flex items-center justify-between">
                    <span className="text-slate-500">Distinct Repos Audited:</span>
                    <span className="text-slate-800 dark:text-slate-200 font-bold">
                      {pingResult.registeredRepositoriesCount ?? 0}
                    </span>
                  </div>

                  <div className="flex items-center justify-between">
                    <span className="text-slate-500">Total Audits Recorded:</span>
                    <span className="text-slate-800 dark:text-slate-200 font-bold">
                      {pingResult.totalAuditsProcessed ?? 0}
                    </span>
                  </div>

                  <div className="flex items-center justify-between">
                    <span className="text-slate-500">HMAC-SHA256 Secret:</span>
                    <span className="text-emerald-600 dark:text-emerald-400 font-bold flex items-center gap-1">
                      <Check className="w-3.5 h-3.5" />
                      <span>{pingResult.hmacVerificationReady ? 'Configured & Ready' : 'Development Fallback'}</span>
                    </span>
                  </div>

                  <div className="flex items-center justify-between pt-2 border-t border-slate-200 dark:border-slate-800 text-[11px]">
                    <span className="text-slate-500">Relay Support:</span>
                    <span className="text-cyan-600 dark:text-cyan-400">
                      {pingResult.relaySupport || 'Smee.io client relay & direct webhook compatible'}
                    </span>
                  </div>
                </div>
              ) : (
                <div className="p-8 text-center text-slate-400 text-xs">
                  Probing gateway status...
                </div>
              )}
            </div>
          )}

          {/* How It Works (Architecture Flow) Tab */}
          {activeTab === 'architecture' && (
            <div className="space-y-4 text-xs">
              <div className="p-3.5 rounded-2xl bg-indigo-50/80 dark:bg-indigo-950/20 border border-indigo-500/20 text-indigo-900 dark:text-indigo-300 flex items-start gap-2.5">
                <Workflow className="w-4 h-4 text-indigo-600 dark:text-indigo-400 shrink-0 mt-0.5" />
                <span>
                  <strong>Webhook Architecture:</strong> How AgentTrace ingests live GitHub PRs, inspects AST structures, and posts reviews in seconds.
                </span>
              </div>

              <div className="space-y-2.5">
                <div className="p-3 rounded-xl border border-slate-200 dark:border-slate-800 bg-slate-50 dark:bg-slate-900/50 flex items-start gap-3">
                  <div className="h-6 w-6 rounded-full bg-emerald-500/20 text-emerald-600 dark:text-emerald-400 flex items-center justify-center font-bold text-xs shrink-0 mt-0.5">
                    1
                  </div>
                  <div>
                    <h5 className="font-bold text-slate-900 dark:text-white">Pull Request Created on GitHub</h5>
                    <p className="text-slate-600 dark:text-slate-400 text-[11px] leading-relaxed">
                      GitHub generates a cryptographic signature with <code className="font-mono">X-Hub-Signature-256</code> and POSTs the JSON payload to the Webhook URL.
                    </p>
                  </div>
                </div>

                <div className="p-3 rounded-xl border border-slate-200 dark:border-slate-800 bg-slate-50 dark:bg-slate-900/50 flex items-start gap-3">
                  <div className="h-6 w-6 rounded-full bg-cyan-500/20 text-cyan-600 dark:text-cyan-400 flex items-center justify-center font-bold text-xs shrink-0 mt-0.5">
                    2
                  </div>
                  <div>
                    <h5 className="font-bold text-slate-900 dark:text-white">HMAC Validation & 202 Ingestion</h5>
                    <p className="text-slate-600 dark:text-slate-400 text-[11px] leading-relaxed">
                      AgentTrace verifies the HMAC-SHA256 signature against your secret. Unauthorized calls are rejected with 401. Valid calls get <code className="font-mono text-emerald-500">202 Accepted</code> instantly.
                    </p>
                  </div>
                </div>

                <div className="p-3 rounded-xl border border-slate-200 dark:border-slate-800 bg-slate-50 dark:bg-slate-900/50 flex items-start gap-3">
                  <div className="h-6 w-6 rounded-full bg-amber-500/20 text-amber-600 dark:text-amber-400 flex items-center justify-center font-bold text-xs shrink-0 mt-0.5">
                    3
                  </div>
                  <div>
                    <h5 className="font-bold text-slate-900 dark:text-white">JavaParser AST Inspection</h5>
                    <p className="text-slate-600 dark:text-slate-400 text-[11px] leading-relaxed">
                      Extracts the git diff, parses class structures, and detects dropped <code className="font-mono">@Transactional</code>, stripped <code className="font-mono">@PreAuthorize</code>, and removed null checks.
                    </p>
                  </div>
                </div>

                <div className="p-3 rounded-xl border border-slate-200 dark:border-slate-800 bg-slate-50 dark:bg-slate-900/50 flex items-start gap-3">
                  <div className="h-6 w-6 rounded-full bg-purple-500/20 text-purple-600 dark:text-purple-400 flex items-center justify-center font-bold text-xs shrink-0 mt-0.5">
                    4
                  </div>
                  <div>
                    <h5 className="font-bold text-slate-900 dark:text-white">Gemini / Groq Intent Verification</h5>
                    <p className="text-slate-600 dark:text-slate-400 text-[11px] leading-relaxed">
                      Evaluates stated PR intent against actual AST modifications to detect unrequested scope creep or architecture drift.
                    </p>
                  </div>
                </div>

                <div className="p-3 rounded-xl border border-slate-200 dark:border-slate-800 bg-slate-50 dark:bg-slate-900/50 flex items-start gap-3">
                  <div className="h-6 w-6 rounded-full bg-emerald-500/20 text-emerald-600 dark:text-emerald-400 flex items-center justify-center font-bold text-xs shrink-0 mt-0.5">
                    5
                  </div>
                  <div>
                    <h5 className="font-bold text-slate-900 dark:text-white">Dashboard Telemetry & PR Auto-Comment</h5>
                    <p className="text-slate-600 dark:text-slate-400 text-[11px] leading-relaxed">
                      Saves records to PostgreSQL, updates the 3D Holographic Integrity Shield in the dashboard, and auto-posts an audit summary comment on GitHub!
                    </p>
                  </div>
                </div>
              </div>
            </div>
          )}
        </div>

        {/* Footer */}
        <div className="px-6 py-4 border-t border-slate-200 dark:border-slate-800 bg-slate-50/50 dark:bg-slate-900/30 flex items-center justify-between">
          <div className="flex items-center gap-2 text-xs text-slate-500">
            <ShieldCheck className="w-4 h-4 text-emerald-500" />
            <span>Deterministic HMAC-SHA256 Verification Active</span>
          </div>
          <button
            onClick={onClose}
            className="px-4 py-2 rounded-xl bg-slate-200 hover:bg-slate-300 dark:bg-slate-800 dark:hover:bg-slate-700 text-slate-800 dark:text-slate-200 text-xs font-bold transition-all cursor-pointer"
          >
            Done
          </button>
        </div>
      </div>
    </div>
  );
};

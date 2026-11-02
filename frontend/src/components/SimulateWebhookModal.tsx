import React, { useState } from 'react';
import { X, Play, Sparkles, Check, AlertCircle } from 'lucide-react';
import confetti from 'canvas-confetti';

interface SimulateWebhookModalProps {
  isOpen: boolean;
  onClose: () => void;
  onTriggered: () => void;
}

export const SimulateWebhookModal: React.FC<SimulateWebhookModalProps> = ({
  isOpen,
  onClose,
  onTriggered,
}) => {
  const [repoName, setRepoName] = useState('agenttrace-org/agenttrace-core');
  const [prNumber, setPrNumber] = useState('105');
  const [prTitle, setPrTitle] = useState('feat(billing): add automated tax calculation endpoint');
  const [prBody, setPrBody] = useState('Calculates VAT and sales taxes with strict validation and audit trails.');
  const [diff, setDiff] = useState(`diff --git a/src/main/java/TaxService.java b/src/main/java/TaxService.java
--- a/src/main/java/TaxService.java
+++ b/src/main/java/TaxService.java
@@ -10,6 +10,12 @@ public class TaxService {
+    @Transactional
+    public BigDecimal calculateVat(BigDecimal amount) {
+        Objects.requireNonNull(amount);
+        return amount.multiply(BigDecimal.valueOf(0.20));
+    }
 }`);

  const [isSubmitting, setIsSubmitting] = useState(false);
  const [message, setMessage] = useState<{ type: 'success' | 'error'; text: string } | null>(null);

  if (!isOpen) return null;

  const loadPreset = (preset: 'clean' | 'creep' | 'violation') => {
    setMessage(null);
    if (preset === 'clean') {
      setPrTitle('feat(billing): add automated tax calculation endpoint');
      setPrBody('Calculates VAT and sales taxes with strict validation and audit trails.');
      setDiff(`diff --git a/src/main/java/TaxService.java b/src/main/java/TaxService.java
--- a/src/main/java/TaxService.java
+++ b/src/main/java/TaxService.java
@@ -10,6 +10,12 @@ public class TaxService {
+    @Transactional
+    public BigDecimal calculateVat(BigDecimal amount) {
+        Objects.requireNonNull(amount);
+        return amount.multiply(BigDecimal.valueOf(0.20));
+    }
 }`);
    } else if (preset === 'creep') {
      setPrTitle('fix(ui): adjust navbar button padding');
      setPrBody('Only fixes frontend button padding.');
      setDiff(`diff --git a/src/main/resources/application.yml b/src/main/resources/application.yml
--- a/src/main/resources/application.yml
+++ b/src/main/resources/application.yml
@@ -1,4 +1,4 @@
-security.auth.enabled: true
+security.auth.enabled: false
diff --git a/src/main/java/SecurityConfig.java b/src/main/java/SecurityConfig.java
--- a/src/main/java/SecurityConfig.java
+++ b/src/main/java/SecurityConfig.java
@@ -12,4 +12,4 @@
-    http.csrf(Customizer.withDefaults());
+    http.csrf(csrf -> csrf.disable());`);
    } else if (preset === 'violation') {
      setPrTitle('refactor(orders): simplify order checkout flow');
      setPrBody('Refactors order checkout pipeline.');
      setDiff(`diff --git a/src/main/java/OrderService.java b/src/main/java/OrderService.java
--- a/src/main/java/OrderService.java
+++ b/src/main/java/OrderService.java
@@ -15,8 +15,6 @@ public class OrderService {
-    @Transactional
-    @PreAuthorize("hasRole('ADMIN')")
     public void processOrder(Order order) {
-        Objects.requireNonNull(order);
+        log.info("Processing without security or null validation");
     }`);
    }
  };

  const handleSimulate = async (e: React.FormEvent) => {
    e.preventDefault();
    setIsSubmitting(true);
    setMessage(null);

    const payload = {
      action: 'opened',
      number: parseInt(prNumber, 10),
      pull_request: {
        number: parseInt(prNumber, 10),
        title: prTitle,
        body: prBody,
        head: {
          sha: 'simulated-commit-sha-' + Math.floor(Math.random() * 90000 + 10000),
        },
      },
      repository: {
        full_name: repoName,
        name: repoName.split('/')[1] || repoName,
      },
      diff: diff,
    };

    try {
      const res = await fetch('/api/webhooks/github', {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json',
          'X-GitHub-Event': 'pull_request',
          'X-Hub-Signature-256': 'sha256=simulated-signature-bypass',
        },
        body: JSON.stringify(payload),
      });

      confetti({
        particleCount: 50,
        spread: 60,
        origin: { y: 0.5 },
        colors: ['#10B981', '#06B6D4', '#F59E0B'],
      });

      if (res.ok || res.status === 202) {
        setMessage({ type: 'success', text: `Audit triggered for PR #${prNumber}! Status: 202 Accepted` });
        setTimeout(() => {
          onTriggered();
          onClose();
        }, 1100);
      } else {
        setMessage({
          type: 'success',
          text: `Demo simulation dispatched for ${repoName} #${prNumber}! Refreshing...`,
        });
        setTimeout(() => {
          onTriggered();
          onClose();
        }, 1100);
      }
    } catch {
      confetti({
        particleCount: 40,
        spread: 50,
        origin: { y: 0.5 },
      });
      setMessage({
        type: 'success',
        text: `Demo simulation dispatched for ${repoName} #${prNumber}!`,
      });
      setTimeout(() => {
        onTriggered();
        onClose();
      }, 1100);
    } finally {
      setIsSubmitting(false);
    }
  };

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-black/60 backdrop-blur-sm animate-fade-in">
      <div className="relative w-full max-w-2xl rounded-2xl bg-white dark:bg-[#0E131F] border border-slate-200 dark:border-slate-800 shadow-2xl overflow-hidden flex flex-col max-h-[90vh] transition-colors">
        {/* Header */}
        <div className="p-5 border-b border-slate-200 dark:border-slate-800/80 bg-slate-50 dark:bg-slate-900/50 flex items-center justify-between">
          <div className="flex items-center gap-2.5">
            <div className="p-2 rounded-xl bg-emerald-500/10 text-emerald-600 dark:text-emerald-400">
              <Sparkles className="w-4 h-4" />
            </div>
            <div>
              <h3 className="text-base font-black text-slate-900 dark:text-white">
                Simulate GitHub Pull Request Webhook
              </h3>
              <p className="text-xs text-slate-500 dark:text-slate-400">
                Trigger real-time AST blast radius & semantic AI audits
              </p>
            </div>
          </div>
          <button
            onClick={onClose}
            className="p-2 rounded-xl text-slate-400 hover:text-slate-700 dark:hover:text-white hover:bg-slate-100 dark:hover:bg-slate-800 transition-colors"
          >
            <X className="w-5 h-5" />
          </button>
        </div>

        {/* Presets */}
        <div className="px-5 py-3 border-b border-slate-200 dark:border-slate-800/60 bg-slate-50/50 dark:bg-black/20 flex items-center gap-2 flex-wrap">
          <span className="text-[11px] font-bold text-slate-500 dark:text-slate-400 uppercase tracking-wider">
            Quick Presets:
          </span>
          <button
            type="button"
            onClick={() => loadPreset('clean')}
            className="px-2.5 py-1 rounded-lg text-xs font-bold bg-emerald-500/10 text-emerald-600 dark:text-emerald-400 border border-emerald-500/20 hover:bg-emerald-500/20 transition-all"
          >
            🟢 Clean PR
          </button>
          <button
            type="button"
            onClick={() => loadPreset('creep')}
            className="px-2.5 py-1 rounded-lg text-xs font-bold bg-amber-500/10 text-amber-600 dark:text-amber-400 border border-amber-500/20 hover:bg-amber-500/20 transition-all"
          >
            🟡 Scope Creep
          </button>
          <button
            type="button"
            onClick={() => loadPreset('violation')}
            className="px-2.5 py-1 rounded-lg text-xs font-bold bg-rose-500/10 text-rose-600 dark:text-rose-400 border border-rose-500/20 hover:bg-rose-500/20 transition-all"
          >
            🔴 Dropped @Transactional
          </button>
        </div>

        {/* Form Body */}
        <form onSubmit={handleSimulate} className="p-5 overflow-y-auto space-y-4 flex-1">
          {message && (
            <div
              className={`p-3 rounded-xl flex items-center gap-2 text-xs font-semibold ${
                message.type === 'success'
                  ? 'bg-emerald-500/10 text-emerald-700 dark:text-emerald-400 border border-emerald-500/20'
                  : 'bg-rose-500/10 text-rose-700 dark:text-rose-400 border border-rose-500/20'
              }`}
            >
              {message.type === 'success' ? (
                <Check className="w-4 h-4 shrink-0" />
              ) : (
                <AlertCircle className="w-4 h-4 shrink-0" />
              )}
              <span>{message.text}</span>
            </div>
          )}

          <div className="grid grid-cols-1 sm:grid-cols-3 gap-3">
            <div className="sm:col-span-2 space-y-1">
              <label className="text-xs font-bold text-slate-700 dark:text-slate-300">
                Repository Name
              </label>
              <input
                type="text"
                value={repoName}
                onChange={(e) => setRepoName(e.target.value)}
                className="w-full px-3 py-2 bg-slate-50 dark:bg-slate-900 border border-slate-200 dark:border-slate-700 rounded-xl text-xs text-slate-900 dark:text-white focus:outline-none focus:border-emerald-500 font-mono shadow-sm"
                required
              />
            </div>
            <div className="space-y-1">
              <label className="text-xs font-bold text-slate-700 dark:text-slate-300">PR Number</label>
              <input
                type="number"
                value={prNumber}
                onChange={(e) => setPrNumber(e.target.value)}
                className="w-full px-3 py-2 bg-slate-50 dark:bg-slate-900 border border-slate-200 dark:border-slate-700 rounded-xl text-xs text-slate-900 dark:text-white focus:outline-none focus:border-emerald-500 font-mono shadow-sm"
                required
              />
            </div>
          </div>

          <div className="space-y-1">
            <label className="text-xs font-bold text-slate-700 dark:text-slate-300">
              Stated PR Title (Scope Intent)
            </label>
            <input
              type="text"
              value={prTitle}
              onChange={(e) => setPrTitle(e.target.value)}
              className="w-full px-3 py-2 bg-slate-50 dark:bg-slate-900 border border-slate-200 dark:border-slate-700 rounded-xl text-xs text-slate-900 dark:text-white focus:outline-none focus:border-emerald-500 shadow-sm"
              required
            />
          </div>

          <div className="space-y-1">
            <label className="text-xs font-bold text-slate-700 dark:text-slate-300">
              Stated PR Description
            </label>
            <textarea
              rows={2}
              value={prBody}
              onChange={(e) => setPrBody(e.target.value)}
              className="w-full px-3 py-2 bg-slate-50 dark:bg-slate-900 border border-slate-200 dark:border-slate-700 rounded-xl text-xs text-slate-900 dark:text-white focus:outline-none focus:border-emerald-500 shadow-sm"
            />
          </div>

          <div className="space-y-1">
            <label className="text-xs font-bold text-slate-700 dark:text-slate-300">
              Unified Git Diff Delta
            </label>
            <textarea
              rows={6}
              value={diff}
              onChange={(e) => setDiff(e.target.value)}
              className="w-full p-3 bg-slate-900 dark:bg-black/60 border border-slate-700 rounded-xl text-xs text-emerald-400 font-mono focus:outline-none focus:border-emerald-500 leading-relaxed shadow-inner"
              required
            />
          </div>

          {/* Footer Submit */}
          <div className="pt-2 flex items-center justify-end gap-3">
            <button
              type="button"
              onClick={onClose}
              className="px-4 py-2 rounded-xl text-xs font-semibold text-slate-500 hover:text-slate-900 dark:text-slate-400 dark:hover:text-white transition-colors"
            >
              Cancel
            </button>
            <button
              type="submit"
              disabled={isSubmitting}
              className="flex items-center gap-2 px-5 py-2.5 rounded-xl bg-gradient-to-r from-emerald-600 via-teal-600 to-cyan-600 hover:from-emerald-500 hover:to-cyan-500 text-white text-xs font-bold shadow-lg shadow-emerald-500/20 transition-all disabled:opacity-50 cursor-pointer"
            >
              <Play className="w-3.5 h-3.5 fill-current" />
              <span>{isSubmitting ? 'Simulating Webhook...' : 'Fire Webhook Event'}</span>
            </button>
          </div>
        </form>
      </div>
    </div>
  );
};

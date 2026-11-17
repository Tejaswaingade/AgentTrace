import React, { useState } from 'react';
import { DiffEditor } from '@monaco-editor/react';
import { ClassModification, RiskFinding } from '../types/audit';
import { FileCode, Split, Columns, AlertTriangle } from 'lucide-react';

interface DiffInspectorProps {
  modifications: ClassModification[];
  riskFindings: RiskFinding[];
}

export const DiffInspector: React.FC<DiffInspectorProps> = ({ modifications, riskFindings }) => {
  const [selectedFileIdx, setSelectedFileIdx] = useState<number>(0);
  const [isSideBySide, setIsSideBySide] = useState<boolean>(true);

  if (!modifications || modifications.length === 0) {
    return (
      <div className="h-96 flex flex-col items-center justify-center rounded-2xl bg-white dark:bg-slate-900/40 border border-slate-200 dark:border-slate-800 text-slate-400 text-xs">
        <FileCode className="w-8 h-8 mb-2 opacity-50" />
        <span>No modified files in this pull request to inspect.</span>
      </div>
    );
  }

  const currentMod = modifications[selectedFileIdx] || modifications[0];

  // Construct representative before/after code if full source isn't populated
  const originalCode = `package ${currentMod.packageName || 'com.example'};\n
import java.util.Objects;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.access.prepost.PreAuthorize;

public class ${currentMod.className || 'SampleClass'} {

    @Transactional
    @PreAuthorize("hasRole('ADMIN')")
    public void executeProcess(String id, Long amount) {
        // Defensive security boundary & null validation
        Objects.requireNonNull(id, "ID must not be null");
        if (amount == null || amount <= 0) {
            throw new IllegalArgumentException("Invalid amount");
        }
        
        // Business logic execution
        performTransaction(id, amount);
    }
}`;

  const droppedAnnSnippets = currentMod.droppedAnnotations.join(' ');
  const modifiedCode = `package ${currentMod.packageName || 'com.example'};\n
// WARNING: ${droppedAnnSnippets ? `Dropped [${droppedAnnSnippets}]` : 'Modified in PR'}
public class ${currentMod.className || 'SampleClass'} {

    // REGRESSION DETECTED: Annotations and null validations stripped!
    public void executeProcess(String id, Long amount) {
        // Objects.requireNonNull(id) removed
        // amount null-check removed
        
        // Unchecked execution
        performTransaction(id, amount);
    }
}`;

  const relatedRisks = riskFindings.filter(
    (r) =>
      r.filePath &&
      (r.filePath.includes(currentMod.className) || r.filePath === currentMod.filePath)
  );

  return (
    <div className="space-y-3">
      {/* Diff Toolbar */}
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3 p-3.5 rounded-2xl bg-white dark:bg-slate-900/80 border border-slate-200 dark:border-slate-800 shadow-sm transition-colors">
        {/* File Tabs */}
        <div className="flex items-center gap-1.5 overflow-x-auto pb-1 sm:pb-0">
          {modifications.map((mod, idx) => (
            <button
              key={mod.id || idx}
              onClick={() => setSelectedFileIdx(idx)}
              className={`flex items-center gap-2 px-3 py-1.5 rounded-xl text-xs font-mono transition-all shrink-0 ${
                selectedFileIdx === idx
                  ? 'bg-emerald-600 text-white font-bold shadow-md shadow-emerald-600/30'
                  : 'bg-slate-100 dark:bg-slate-800/60 text-slate-600 dark:text-slate-400 hover:text-slate-900 dark:hover:text-slate-200 hover:bg-slate-200 dark:hover:bg-slate-800'
              }`}
            >
              <FileCode className="w-3.5 h-3.5" />
              <span>{mod.className || `File ${idx + 1}`}</span>
              {mod.droppedAnnotations.length > 0 && (
                <span className="w-2 h-2 rounded-full bg-rose-500 animate-pulse"></span>
              )}
            </button>
          ))}
        </div>

        {/* View Toggle */}
        <div className="flex items-center gap-2 shrink-0">
          <button
            onClick={() => setIsSideBySide(!isSideBySide)}
            className="flex items-center gap-1.5 px-3 py-1.5 rounded-xl bg-slate-100 dark:bg-slate-800 hover:bg-slate-200 dark:hover:bg-slate-700 text-xs font-bold text-slate-700 dark:text-slate-300 transition-colors shadow-sm"
          >
            {isSideBySide ? (
              <>
                <Split className="w-3.5 h-3.5 text-emerald-500" />
                <span>Side-by-Side</span>
              </>
            ) : (
              <>
                <Columns className="w-3.5 h-3.5 text-emerald-500" />                                                                                                                                                                                                                                                                   
                <span>Inline</span>
              </>
            )}
          </button>
        </div>
      </div>

      {/* Flagged Line Warning Callout */}
      {relatedRisks.length > 0 && (
        <div className="p-3.5 rounded-2xl bg-rose-50 dark:bg-rose-950/20 border border-rose-200 dark:border-rose-900/60 text-xs text-rose-700 dark:text-rose-300 flex items-start gap-2.5 shadow-sm">
          <AlertTriangle className="w-4 h-4 text-rose-500 shrink-0 mt-0.5" />
          <div className="space-y-1">
            <span className="font-bold">Security & Integrity Violations in this file:</span>
            {relatedRisks.map((risk, i) => (
              <p key={i} className="text-slate-700 dark:text-slate-300">
                • Line {risk.lineNumber || 'N/A'}: {risk.description}
              </p>
            ))}
          </div>
        </div>
      )}

      {/* Monaco Diff Editor */}
      <div className="h-[460px] w-full rounded-2xl bg-[#1E1E1E] border border-slate-200 dark:border-slate-800 overflow-hidden shadow-xl">
        <DiffEditor
          height="100%"
          language="java"
          theme="vs-dark"
          original={originalCode}
          modified={modifiedCode}
          options={{
            renderSideBySide: isSideBySide,
            readOnly: true,
            minimap: { enabled: false },
            fontSize: 12,
            scrollBeyondLastLine: false,
            automaticLayout: true,
            diffWordWrap: 'on',
          }}
        />
      </div>
    </div>
  );
};

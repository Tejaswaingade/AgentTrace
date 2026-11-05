import React, { useMemo } from 'react';
import {
  ReactFlow,
  Background,
  Controls,
  MiniMap,
  Node,
  Edge,
  MarkerType,
  BackgroundVariant,
} from '@xyflow/react';
import '@xyflow/react/dist/style.css';
import { ClassModification } from '../types/audit';
import { Layers, AlertTriangle, Code, Globe, Sparkles, CheckCircle2, Shield } from 'lucide-react';

interface BlastRadiusGraphProps {
  modifications: ClassModification[];
}

export const BlastRadiusGraph: React.FC<BlastRadiusGraphProps> = ({ modifications }) => {
  const { nodes, edges } = useMemo(() => {
    const generatedNodes: Node[] = [];
    const generatedEdges: Edge[] = [];

    if (!modifications || modifications.length === 0) {
      generatedNodes.push({
        id: 'clean-ast',
        position: { x: 220, y: 130 },
        data: {
          label: (
            <div className="text-center space-y-2 p-2">
              <div className="flex items-center justify-center gap-2 text-emerald-400 font-bold">
                <CheckCircle2 className="w-5 h-5" />
                <span className="text-sm">AST Invariants Verified</span>
              </div>
              <p className="text-xs text-slate-300 max-w-sm leading-relaxed">
                No AST structural modifications (such as dropped <code className="text-emerald-400 font-mono">@Transactional</code> or removed null-checks) were flagged in this changeset.
              </p>
            </div>
          ),
        },
        style: {
          background: '#0B1E19',
          color: '#FFFFFF',
          border: '1.5px solid #10B981',
          borderRadius: '16px',
          padding: '16px',
          boxShadow: '0 0 20px rgba(16, 185, 129, 0.2)',
          width: 380,
        },
      });
      return { nodes: generatedNodes, edges: generatedEdges };
    }

    let classY = 40;

    modifications.forEach((mod, classIdx) => {
      const classId = `class-${classIdx}`;
      const hasDroppedSecurity = mod.droppedAnnotations.some(
        (a) => a.includes('Transactional') || a.includes('PreAuthorize') || a.includes('Secured')
      );
      const isCritical = hasDroppedSecurity || mod.droppedNullChecksCount >= 2;

      // 1. Modified Class Node (Left Column: x = 40)
      generatedNodes.push({
        id: classId,
        position: { x: 40, y: classY },
        data: {
          label: (
            <div className="text-left space-y-1">
              <div className="flex items-center gap-1.5">
                {isCritical ? (
                  <AlertTriangle className="w-3.5 h-3.5 text-rose-400 shrink-0" />
                ) : (
                  <Layers className="w-3.5 h-3.5 text-emerald-400 shrink-0" />
                )}
                <span className="font-mono font-bold text-xs truncate max-w-[180px] text-white">
                  {mod.className || 'Java Class'}
                </span>
              </div>
              <div className="text-[10px] text-slate-300 font-mono truncate max-w-[200px]">
                {mod.packageName || mod.filePath}
              </div>
              {mod.droppedAnnotations.length > 0 && (
                <div className="pt-1 flex flex-wrap gap-1">
                  {mod.droppedAnnotations.map((ann, i) => (
                    <span
                      key={i}
                      className="px-1.5 py-0.5 rounded bg-rose-500/20 text-rose-300 text-[9px] font-mono border border-rose-500/30 font-semibold"
                    >
                      Dropped {ann} ⚠️
                    </span>
                  ))}
                </div>
              )}
              {mod.droppedNullChecksCount > 0 && (
                <div className="text-[10px] text-rose-400 font-mono font-semibold">
                  ⚠️ -{mod.droppedNullChecksCount} defensive null-checks removed
                </div>
              )}
            </div>
          ),
        },
        style: {
          background: isCritical ? '#2B1115' : '#0B1E19',
          color: '#FFFFFF',
          border: isCritical ? '2px solid #F43F5E' : '1.5px solid #10B981',
          borderRadius: '12px',
          padding: '14px',
          width: 260,
          boxShadow: isCritical
            ? '0 0 16px rgba(244, 63, 94, 0.3)'
            : '0 0 16px rgba(16, 185, 129, 0.2)',
        },
      });

      // 2. Affected Methods (Middle Column: x = 380)
      const methods =
        mod.modifiedMethods && mod.modifiedMethods.length > 0
          ? mod.modifiedMethods
          : ['executePipeline()', 'validateInvariants()'];

      methods.forEach((method, methodIdx) => {
        const methodId = `method-${classIdx}-${methodIdx}`;
        const methodY = classY + methodIdx * 90;

        generatedNodes.push({
          id: methodId,
          position: { x: 380, y: methodY },
          data: {
            label: (
              <div className="text-left space-y-1">
                <div className="flex items-center gap-1.5 text-cyan-400">
                  <Code className="w-3.5 h-3.5 shrink-0" />
                  <span className="font-mono text-xs font-bold truncate max-w-[200px] text-white">
                    {method}
                  </span>
                </div>
                <div className="text-[10px] text-slate-400 font-mono">
                  AST Visitor Traversal
                </div>
              </div>
            ),
          },
          style: {
            background: '#0B1726',
            color: '#FFFFFF',
            border: '1.5px solid #06B6D4',
            borderRadius: '10px',
            padding: '12px',
            width: 250,
            boxShadow: '0 4px 10px rgba(6, 182, 212, 0.15)',
          },
        });

        // Edge: Class ➔ Method
        generatedEdges.push({
          id: `edge-${classId}-${methodId}`,
          source: classId,
          target: methodId,
          style: { stroke: isCritical ? '#F43F5E' : '#10B981', strokeWidth: 2 },
          markerEnd: {
            type: MarkerType.ArrowClosed,
            color: isCritical ? '#F43F5E' : '#10B981',
          },
        });

        // 3. Exposed Endpoints (Right Column: x = 710)
        const endpointId = `endpoint-${classIdx}-${methodIdx}`;
        const endpointY = methodY;

        generatedNodes.push({
          id: endpointId,
          position: { x: 710, y: endpointY },
          data: {
            label: (
              <div className="text-left space-y-1">
                <div className="flex items-center gap-1.5 text-teal-400">
                  <Globe className="w-3.5 h-3.5 shrink-0" />
                  <span className="font-mono text-xs font-bold text-white">
                    /api/v1/orders/refund
                  </span>
                </div>
                <div className="text-[10px] text-slate-400 font-mono">
                  REST Controller Endpoint
                </div>
              </div>
            ),
          },
          style: {
            background: '#081D1A',
            color: '#FFFFFF',
            border: '1.5px solid #10B981',
            borderRadius: '10px',
            padding: '12px',
            width: 220,
            boxShadow: '0 4px 10px rgba(16, 185, 129, 0.15)',
          },
        });

        // Edge: Method ➔ Endpoint
        generatedEdges.push({
          id: `edge-${methodId}-${endpointId}`,
          source: methodId,
          target: endpointId,
          style: { stroke: '#10B981', strokeWidth: 2 },
          markerEnd: {
            type: MarkerType.ArrowClosed,
            color: '#10B981',
          },
        });
      });

      classY += Math.max(methods.length * 95, 140) + 30;
    });

    return { nodes: generatedNodes, edges: generatedEdges };
  }, [modifications]);

  return (
    <div className="space-y-3">
      {/* Structural Pipeline Explanation Bar */}
      <div className="p-3.5 rounded-2xl bg-white dark:bg-slate-900/80 border border-slate-200 dark:border-slate-800 shadow-sm flex flex-col sm:flex-row sm:items-center justify-between gap-3 text-xs transition-colors">
        <div className="flex items-center gap-2">
          <Shield className="w-4 h-4 text-emerald-500" />
          <span className="font-bold text-slate-800 dark:text-slate-200">
            AST Blast Radius Propagation Flow:
          </span>
        </div>
        <div className="flex items-center gap-2 text-[11px] font-mono text-slate-600 dark:text-slate-300 flex-wrap">
          <span className="px-2 py-0.5 rounded-md bg-emerald-500/10 text-emerald-600 dark:text-emerald-400 border border-emerald-500/20 font-bold">
            1. Modified Class
          </span>
          <span>➔</span>
          <span className="px-2 py-0.5 rounded-md bg-cyan-500/10 text-cyan-600 dark:text-cyan-400 border border-cyan-500/20 font-bold">
            2. Affected Methods
          </span>
          <span>➔</span>
          <span className="px-2 py-0.5 rounded-md bg-teal-500/10 text-teal-600 dark:text-teal-400 border border-teal-500/20 font-bold">
            3. Exposed Endpoints
          </span>
        </div>
      </div>

      <div className="h-[480px] w-full rounded-2xl bg-[#070B12] border border-slate-200 dark:border-slate-800 overflow-hidden relative shadow-inner">
        {/* Legend Header */}
        <div className="absolute top-3 left-4 z-10 flex items-center gap-3 bg-white/90 dark:bg-slate-900/90 backdrop-blur-md px-3.5 py-1.5 rounded-xl border border-slate-200 dark:border-slate-800 text-xs shadow-md">
          <span className="text-slate-600 dark:text-slate-300 font-bold flex items-center gap-1.5">
            <Sparkles className="w-3.5 h-3.5 text-emerald-500" />
            AST Blast Radius:
          </span>
          <span className="flex items-center gap-1 font-mono text-[11px] text-emerald-500 font-bold">
            <span className="h-2 w-2 rounded-full bg-emerald-500"></span> Class
          </span>
          <span className="flex items-center gap-1 font-mono text-[11px] text-cyan-400 font-bold">
            <span className="h-2 w-2 rounded-full bg-cyan-400"></span> Method
          </span>
          <span className="flex items-center gap-1 font-mono text-[11px] text-teal-400 font-bold">
            <span className="h-2 w-2 rounded-full bg-teal-400"></span> Route
          </span>
        </div>

        <ReactFlow
          nodes={nodes}
          edges={edges}
          fitView
          nodesDraggable={true}
          nodesConnectable={false}
          className="bg-transparent"
        >
          <Background variant={BackgroundVariant.Dots} gap={16} size={1} color="#334155" />
          <Controls className="bg-slate-900 text-white border-slate-700" />
          <MiniMap
            nodeColor={(n) => {
              if (n.id.includes('endpoint')) return '#10B981';
              if (n.id.includes('method')) return '#06B6D4';
              return '#10B981';
            }}
            className="bg-slate-900 border-slate-800 rounded-lg overflow-hidden"
            maskColor="rgba(0, 0, 0, 0.6)"
          />
        </ReactFlow>
      </div>
    </div>
  );
};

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
import { Layers, AlertTriangle, Code, Globe, Sparkles } from 'lucide-react';

interface BlastRadiusGraphProps {
  modifications: ClassModification[];
}

export const BlastRadiusGraph: React.FC<BlastRadiusGraphProps> = ({ modifications }) => {
  const { nodes, edges } = useMemo(() => {
    const generatedNodes: Node[] = [];
    const generatedEdges: Edge[] = [];

    if (!modifications || modifications.length === 0) {
      generatedNodes.push({
        id: 'no-mods',
        position: { x: 250, y: 150 },
        data: { label: 'No AST structural modifications detected in this PR' },
        style: {
          background: '#0F172A',
          color: '#94A3B8',
          border: '1px solid #334155',
          borderRadius: '12px',
          padding: '16px',
          fontSize: '12px',
          fontWeight: '500',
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
            </div>
          ),
        },
        style: {
          background: isCritical ? '#2B1115' : '#0B1E19',
          color: '#FFFFFF',
          border: isCritical ? '2px solid #F43F5E' : '1.5px solid #10B981',
          borderRadius: '12px',
          padding: '14px',
          width: 250,
          boxShadow: isCritical
            ? '0 0 16px rgba(244, 63, 94, 0.3)'
            : '0 0 16px rgba(16, 185, 129, 0.2)',
        },
      });

      // 2. Affected Methods (Middle Column: x = 380)
      const methods =
        mod.modifiedMethods && mod.modifiedMethods.length > 0
          ? mod.modifiedMethods
          : [`${mod.className}.execute()`];

      methods.forEach((method, mIdx) => {
        const methodId = `${classId}-method-${mIdx}`;
        const methodY = classY + mIdx * 90;

        generatedNodes.push({
          id: methodId,
          position: { x: 380, y: methodY },
          data: {
            label: (
              <div className="text-left space-y-1">
                <div className="flex items-center gap-1.5 text-cyan-400">
                  <Code className="w-3.5 h-3.5" />
                  <span className="text-[11px] font-bold">Affected Method</span>
                </div>
                <div className="font-mono text-xs text-slate-100 break-all leading-tight">
                  {method}
                </div>
              </div>
            ),
          },
          style: {
            background: '#091A24',
            color: '#F8FAFC',
            border: '1px solid #06B6D4',
            borderRadius: '10px',
            padding: '12px',
            width: 240,
            boxShadow: '0 4px 10px rgba(6, 182, 212, 0.15)',
          },
        });

        // Edge: Class ➔ Method
        generatedEdges.push({
          id: `edge-${classId}-${methodId}`,
          source: classId,
          target: methodId,
          animated: isCritical,
          style: {
            stroke: isCritical ? '#F43F5E' : '#06B6D4',
            strokeWidth: 2,
          },
          markerEnd: {
            type: MarkerType.ArrowClosed,
            color: isCritical ? '#F43F5E' : '#06B6D4',
          },
        });

        // 3. Exposed Endpoint / Service Consumer (Right Column: x = 700)
        const endpointId = `${methodId}-endpoint`;
        const endpointName = mod.className.toLowerCase().includes('order')
          ? '/api/v1/orders'
          : mod.className.toLowerCase().includes('payment')
          ? '/api/v1/payments/refund'
          : '/api/v1/' + (mod.className.toLowerCase().replace('service', '') || 'resource');

        generatedNodes.push({
          id: endpointId,
          position: { x: 700, y: methodY },
          data: {
            label: (
              <div className="text-left space-y-1">
                <div className="flex items-center gap-1.5 text-emerald-400">
                  <Globe className="w-3.5 h-3.5" />
                  <span className="text-[11px] font-bold">Exposed API Route</span>
                </div>
                <div className="font-mono text-xs text-emerald-300 font-bold truncate">
                  {endpointName}
                </div>
              </div>
            ),
          },
          style: {
            background: '#06281E',
            color: '#ECFDF5',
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
  );
};

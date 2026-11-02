import React, { useEffect, useRef } from 'react';

interface Point3D {
  x: number;
  y: number;
  z: number;
  color: string;
  size: number;
}

interface HolographicShield3DProps {
  score?: number;
  isDark?: boolean;
}

export const HolographicShield3D: React.FC<HolographicShield3DProps> = ({
  score = 94,
  isDark = false,
}) => {
  const canvasRef = useRef<HTMLCanvasElement>(null);
  const mouseRef = useRef<{ x: number; y: number; isHover: boolean }>({
    x: 0,
    y: 0,
    isHover: false,
  });

  useEffect(() => {
    const canvas = canvasRef.current;
    if (!canvas) return;
    const ctx = canvas.getContext('2d');
    if (!ctx) return;

    let animationFrameId: number;
    let angleX = 0.2;
    let angleY = 0.3;

    // Generate 3D sphere points (AST nodes & integrity vectors)
    const points: Point3D[] = [];
    const count = 52;
    const radius = 68;

    // Fresh colors: mint emerald, arctic cyan, solar amber (No blue or purple!)
    const colorPalette = isDark
      ? ['#10B981', '#34D399', '#06B6D4', '#2DD4BF', '#F59E0B']
      : ['#059669', '#10B981', '#0891B2', '#0D9488', '#D97706'];

    for (let i = 0; i < count; i++) {
      const phi = Math.acos(-1 + (2 * i) / count);
      const theta = Math.sqrt(count * Math.PI) * phi;

      points.push({
        x: radius * Math.cos(theta) * Math.sin(phi),
        y: radius * Math.sin(theta) * Math.sin(phi),
        z: radius * Math.cos(phi),
        color: colorPalette[i % colorPalette.length],
        size: Math.random() * 2.2 + 1.8,
      });
    }

    const handleMouseMove = (e: MouseEvent) => {
      const rect = canvas.getBoundingClientRect();
      mouseRef.current = {
        x: (e.clientX - rect.left - rect.width / 2) / (rect.width / 2),
        y: (e.clientY - rect.top - rect.height / 2) / (rect.height / 2),
        isHover: true,
      };
    };

    const handleMouseLeave = () => {
      mouseRef.current.isHover = false;
    };

    canvas.addEventListener('mousemove', handleMouseMove);
    canvas.addEventListener('mouseleave', handleMouseLeave);

    const render = () => {
      ctx.clearRect(0, 0, canvas.width, canvas.height);

      const cx = canvas.width / 2;
      const cy = canvas.height / 2;
      const focalLength = 190;

      // Gentle auto-rotation modulated by mouse tracking
      if (mouseRef.current.isHover) {
        angleY += (mouseRef.current.x * 0.05 - angleY * 0.1) * 0.08 + 0.008;
        angleX += (-mouseRef.current.y * 0.05 - angleX * 0.1) * 0.08 + 0.004;
      } else {
        angleY += 0.012;
        angleX += 0.006;
      }

      const cosX = Math.cos(angleX);
      const sinX = Math.sin(angleX);
      const cosY = Math.cos(angleY);
      const sinY = Math.sin(angleY);

      // Project 3D points to 2D
      const projected = points.map((p) => {
        // Rotate around Y
        const x1 = p.x * cosY + p.z * sinY;
        const z1 = -p.x * sinY + p.z * cosY;

        // Rotate around X
        const y1 = p.y * cosX - z1 * sinX;
        const z2 = p.y * sinX + z1 * cosX;

        // Perspective projection
        const scale = focalLength / (focalLength + z2);
        const x2d = cx + x1 * scale;
        const y2d = cy + y1 * scale;
        const alpha = Math.max(0.18, Math.min(1, (z2 + radius) / (2 * radius) + 0.2));

        return { x: x2d, y: y2d, z: z2, scale, alpha, color: p.color, size: p.size * scale };
      });

      // Sort by depth (painter's algorithm)
      projected.sort((a, b) => a.z - b.z);

      // Draw connecting lines between nearby points
      ctx.lineWidth = 0.8;
      for (let i = 0; i < projected.length; i++) {
        for (let j = i + 1; j < projected.length; j++) {
          const dx = projected[i].x - projected[j].x;
          const dy = projected[i].y - projected[j].y;
          const dist = Math.sqrt(dx * dx + dy * dy);

          if (dist < 36) {
            const lineAlpha = (1 - dist / 36) * Math.min(projected[i].alpha, projected[j].alpha) * 0.45;
            ctx.strokeStyle = isDark
              ? `rgba(16, 185, 129, ${lineAlpha})`
              : `rgba(5, 150, 105, ${lineAlpha * 0.9})`;
            ctx.beginPath();
            ctx.moveTo(projected[i].x, projected[i].y);
            ctx.lineTo(projected[j].x, projected[j].y);
            ctx.stroke();
          }
        }
      }

      // Draw points with ambient 3D glow
      projected.forEach((p) => {
        ctx.fillStyle = p.color;
        ctx.globalAlpha = p.alpha;
        ctx.beginPath();
        ctx.arc(p.x, p.y, Math.max(1.2, p.size), 0, Math.PI * 2);
        ctx.fill();

        // Extra soft specular halo on foreground points
        if (p.z > 20) {
          ctx.fillStyle = isDark ? '#FFFFFF' : '#34D399';
          ctx.globalAlpha = p.alpha * 0.6;
          ctx.beginPath();
          ctx.arc(p.x, p.y, p.size * 0.5, 0, Math.PI * 2);
          ctx.fill();
        }
      });

      ctx.globalAlpha = 1.0;

      // Draw subtle central holographic ring
      ctx.strokeStyle = isDark ? 'rgba(52, 211, 153, 0.2)' : 'rgba(16, 185, 129, 0.25)';
      ctx.lineWidth = 1.5;
      ctx.beginPath();
      ctx.arc(cx, cy, 26, 0, Math.PI * 2);
      ctx.stroke();

      animationFrameId = requestAnimationFrame(render);
    };

    render();

    return () => {
      cancelAnimationFrame(animationFrameId);
      canvas.removeEventListener('mousemove', handleMouseMove);
      canvas.removeEventListener('mouseleave', handleMouseLeave);
    };
  }, [isDark]);

  return (
    <div className="relative flex items-center justify-center select-none">
      <canvas
        ref={canvasRef}
        width={180}
        height={180}
        className="w-[180px] h-[180px] cursor-grab active:cursor-grabbing"
        title="Interactive 3D Holographic Integrity Shield - Drag or move mouse to rotate"
      />
      {/* Floating Center Badge */}
      <div className="absolute inset-0 flex flex-col items-center justify-center pointer-events-none">
        <span className="text-[10px] font-black tracking-widest uppercase text-emerald-600 dark:text-emerald-400">
          AST
        </span>
        <span className="text-sm font-black text-slate-800 dark:text-white font-mono">
          {score}%
        </span>
      </div>
    </div>
  );
};


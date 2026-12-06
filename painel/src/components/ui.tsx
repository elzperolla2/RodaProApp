import React, { useEffect, useState } from 'react';
import {
  AlertTriangle,
  CheckCircle2,
  ChevronLeft,
  ChevronRight,
  Info,
  X,
  XCircle,
} from 'lucide-react';

export interface ToastMessage {
  id: string;
  type: 'success' | 'error' | 'info' | 'warning';
  text: string;
}

export function ToastContainer({
  toasts,
  onDismiss,
}: {
  toasts: ToastMessage[];
  onDismiss: (id: string) => void;
}) {
  if (toasts.length === 0) return null;
  return (
    <div className="fixed bottom-4 right-4 z-50 flex flex-col gap-2 max-w-sm w-full pointer-events-none">
      {toasts.map((t) => {
        const tone =
          t.type === 'success'
            ? 'border-[#25D366]/40 text-[#25D366]'
            : t.type === 'error'
            ? 'border-[#ff4757]/40 text-[#ff4757]'
            : t.type === 'warning'
            ? 'border-[#ffd23f]/40 text-[#ffd23f]'
            : 'border-[#4a9eff]/40 text-[#4a9eff]';
        const Icon =
          t.type === 'success'
            ? CheckCircle2
            : t.type === 'error'
            ? XCircle
            : t.type === 'warning'
            ? AlertTriangle
            : Info;

        return (
          <div
            key={t.id}
            className={`pointer-events-auto flex items-start gap-3 bg-[#141a2a] border ${tone} rounded-lg px-4 py-3 shadow-lg`}
          >
            <Icon className="w-4 h-4 mt-0.5 shrink-0" />
            <p className="text-sm text-[#e6ebff] flex-1 leading-snug">{t.text}</p>
            <button
              type="button"
              onClick={() => onDismiss(t.id)}
              className="text-[#8b93b0] hover:text-[#e6ebff] transition-colors"
              aria-label="Fechar aviso"
            >
              <X className="w-4 h-4" />
            </button>
          </div>
        );
      })}
    </div>
  );
}

// Estado semântico com ícone + texto explícito (sem pílulas genéricas ou apenas cor)
export function StatusLabel({
  tone,
  label,
}: {
  tone: 'green' | 'amber' | 'red' | 'blue' | 'muted';
  label: string;
}) {
  const styles = {
    green: 'text-[#25D366]',
    amber: 'text-[#ffd23f]',
    red: 'text-[#ff4757]',
    blue: 'text-[#4a9eff]',
    muted: 'text-[#8b93b0]',
  }[tone];

  const Icon =
    tone === 'green'
      ? CheckCircle2
      : tone === 'amber'
      ? AlertTriangle
      : tone === 'red'
      ? XCircle
      : Info;

  return (
    <span className={`inline-flex items-center gap-1.5 text-xs font-medium whitespace-nowrap ${styles}`}>
      <Icon className="w-3.5 h-3.5 shrink-0" />
      <span>{label}</span>
    </span>
  );
}

export function Modal({
  open,
  title,
  subtitle,
  onClose,
  children,
  maxWidth = 'max-w-xl',
}: {
  open: boolean;
  title: string;
  subtitle?: string;
  onClose: () => void;
  children: React.ReactNode;
  maxWidth?: string;
}) {
  useEffect(() => {
    if (!open) return;
    const onKey = (e: KeyboardEvent) => {
      if (e.key === 'Escape') onClose();
    };
    window.addEventListener('keydown', onKey);
    return () => window.removeEventListener('keydown', onKey);
  }, [open, onClose]);

  if (!open) return null;

  return (
    <div
      className="fixed inset-0 z-40 flex items-end sm:items-center justify-center bg-black/75 p-0 sm:p-4 overflow-y-auto"
      onMouseDown={(e) => {
        if (e.target === e.currentTarget) onClose();
      }}
    >
      <div
        className={`w-full ${maxWidth} bg-[#141a2a] border border-[#232b42] rounded-t-2xl sm:rounded-xl shadow-2xl overflow-hidden flex flex-col max-h-[100dvh] sm:max-h-[calc(100dvh-2rem)] my-0 sm:my-auto`}
      >
        <div className="flex items-start justify-between gap-3 px-4 sm:px-6 py-3 sm:py-4 border-b border-[#232b42] shrink-0">
          <div className="min-w-0">
            <h2 className="text-base font-semibold text-[#e6ebff] font-display truncate">{title}</h2>
            {subtitle && <p className="text-xs text-[#8b93b0] mt-0.5">{subtitle}</p>}
          </div>
          <button
            type="button"
            onClick={onClose}
            className="text-[#8b93b0] hover:text-[#e6ebff] p-2 -mr-1 rounded-md hover:bg-[#232b42]/50 transition-colors shrink-0"
            aria-label="Fechar janela"
          >
            <X className="w-4 h-4" />
          </button>
        </div>
        <div className="p-4 sm:p-6 overflow-y-auto flex-1 min-h-0">{children}</div>
      </div>
    </div>
  );
}

export function Pagination({
  page,
  pageSize,
  total,
  onPageChange,
}: {
  page: number;
  pageSize: number;
  total: number;
  onPageChange: (nextPage: number) => void;
}) {
  const totalPages = Math.max(1, Math.ceil(total / pageSize));
  return (
    <div className="flex items-center justify-between gap-4 px-4 py-3 border-t border-[#232b42] text-xs text-[#8b93b0]">
      <span className="tabular-nums">
        Mostrando {total === 0 ? 0 : (page - 1) * pageSize + 1}–
        {Math.min(page * pageSize, total)} de {total} registros
      </span>
      <div className="flex items-center gap-2">
        <button
          type="button"
          disabled={page <= 1}
          onClick={() => onPageChange(page - 1)}
          className="inline-flex items-center gap-1 px-2.5 py-1.5 rounded border border-[#232b42] text-[#e6ebff] disabled:opacity-40 hover:bg-[#232b42]/40 transition-colors"
        >
          <ChevronLeft className="w-3.5 h-3.5" />
          <span>Anterior</span>
        </button>
        <span className="font-mono tabular-nums px-2">
          {page} / {totalPages}
        </span>
        <button
          type="button"
          disabled={page >= totalPages}
          onClick={() => onPageChange(page + 1)}
          className="inline-flex items-center gap-1 px-2.5 py-1.5 rounded border border-[#232b42] text-[#e6ebff] disabled:opacity-40 hover:bg-[#232b42]/40 transition-colors"
        >
          <span>Próxima</span>
          <ChevronRight className="w-3.5 h-3.5" />
        </button>
      </div>
    </div>
  );
}

export function TableSkeleton({ rows = 6, cols = 6 }: { rows?: number; cols?: number }) {
  return (
    <div className="divide-y divide-[#232b42]">
      {Array.from({ length: rows }).map((_, r) => (
        <div key={r} className="flex items-center gap-4 px-4 py-3">
          {Array.from({ length: cols }).map((__, c) => (
            <div
              key={c}
              className="h-4 bg-[#232b42]/60 rounded flex-1 animate-pulse"
            />
          ))}
        </div>
      ))}
    </div>
  );
}

export function EmptyState({
  title,
  description,
  action,
}: {
  title: string;
  description: string;
  action?: React.ReactNode;
}) {
  return (
    <div className="py-14 px-6 text-center">
      <p className="text-sm font-semibold text-[#e6ebff]">{title}</p>
      <p className="text-xs text-[#8b93b0] mt-1 max-w-md mx-auto">{description}</p>
      {action && <div className="mt-4">{action}</div>}
    </div>
  );
}

// Gráfico de linha SVG responsivo com tooltip tabular
export function SvgLineChart({
  data,
  color = '#4a9eff',
  valueFormatter = (v: number) => String(v),
}: {
  data: Array<{ label: string; value: number }>;
  color?: string;
  valueFormatter?: (v: number) => string;
}) {
  const [hoverIdx, setHoverIdx] = useState<number | null>(null);
  if (data.length === 0) {
    return (
      <div className="h-48 flex items-center justify-center text-xs text-[#8b93b0]">
        Sem dados no período selecionado.
      </div>
    );
  }

  const width = 560;
  const height = 190;
  const padX = 32;
  const padY = 20;
  const maxVal = Math.max(1, ...data.map((d) => d.value));

  const points = data.map((d, i) => {
    const x =
      data.length === 1
        ? width / 2
        : padX + (i / (data.length - 1)) * (width - padX * 2);
    const y = height - padY - (d.value / maxVal) * (height - padY * 2);
    return { x, y, ...d };
  });

  const pathD = points
    .map((p, i) => `${i === 0 ? 'M' : 'L'} ${p.x.toFixed(1)} ${p.y.toFixed(1)}`)
    .join(' ');
  const areaD = `${pathD} L ${points[points.length - 1].x.toFixed(1)} ${
    height - padY
  } L ${points[0].x.toFixed(1)} ${height - padY} Z`;

  const hovered = hoverIdx !== null ? points[hoverIdx] : null;

  return (
    <div className="relative">
      <svg viewBox={`0 0 ${width} ${height}`} className="w-full h-48 overflow-visible">
        {[0, 0.5, 1].map((frac) => {
          const y = height - padY - frac * (height - padY * 2);
          return (
            <line
              key={frac}
              x1={padX}
              x2={width - padX}
              y1={y}
              y2={y}
              stroke="#232b42"
              strokeDasharray="3 3"
            />
          );
        })}
        <path d={areaD} fill={color} fillOpacity={0.1} />
        <path d={pathD} fill="none" stroke={color} strokeWidth={2.2} strokeLinejoin="round" />
        {points.map((p, i) => (
          <g key={p.label}>
            <circle
              cx={p.x}
              cy={p.y}
              r={hoverIdx === i ? 5 : 3}
              fill={hoverIdx === i ? '#ffd23f' : color}
              className="transition-all cursor-pointer"
              onMouseEnter={() => setHoverIdx(i)}
              onMouseLeave={() => setHoverIdx(null)}
            />
            {(i === 0 || i === points.length - 1 || i % 3 === 0) && (
              <text
                x={p.x}
                y={height - 4}
                textAnchor="middle"
                fill="#8b93b0"
                fontSize="10"
                fontFamily="JetBrains Mono, monospace"
              >
                {p.label.slice(5)}
              </text>
            )}
          </g>
        ))}
      </svg>
      {hovered && (
        <div className="absolute top-1 right-2 bg-[#0a0d14] border border-[#232b42] rounded px-2.5 py-1 text-xs font-mono tabular-nums text-[#e6ebff]">
          {hovered.label}: <span className="text-[#ffd23f]">{valueFormatter(hovered.value)}</span>
        </div>
      )}
    </div>
  );
}

// Gráfico de barras SVG
export function SvgBarChart({
  data,
  color = '#25D366',
  valueFormatter = (v: number) => String(v),
}: {
  data: Array<{ label: string; value: number }>;
  color?: string;
  valueFormatter?: (v: number) => string;
}) {
  const [hoverIdx, setHoverIdx] = useState<number | null>(null);
  if (data.length === 0) {
    return (
      <div className="h-48 flex items-center justify-center text-xs text-[#8b93b0]">
        Sem dados no período selecionado.
      </div>
    );
  }

  const width = 560;
  const height = 190;
  const padX = 28;
  const padY = 22;
  const maxVal = Math.max(1, ...data.map((d) => d.value));
  const slotW = (width - padX * 2) / data.length;
  const barW = Math.max(8, Math.min(26, slotW * 0.62));
  const hovered = hoverIdx !== null ? data[hoverIdx] : null;

  return (
    <div className="relative">
      <svg viewBox={`0 0 ${width} ${height}`} className="w-full h-48 overflow-visible">
        {[0, 0.5, 1].map((frac) => {
          const y = height - padY - frac * (height - padY * 2);
          return (
            <line
              key={frac}
              x1={padX}
              x2={width - padX}
              y1={y}
              y2={y}
              stroke="#232b42"
              strokeDasharray="3 3"
            />
          );
        })}
        {data.map((d, i) => {
          const barH = Math.max(2, (d.value / maxVal) * (height - padY * 2));
          const x = padX + i * slotW + (slotW - barW) / 2;
          const y = height - padY - barH;
          return (
            <g key={d.label}>
              <rect
                x={x}
                y={y}
                width={barW}
                height={barH}
                rx={3}
                fill={hoverIdx === i ? '#ffd23f' : color}
                fillOpacity={hoverIdx === i ? 0.95 : 0.8}
                className="cursor-pointer transition-colors"
                onMouseEnter={() => setHoverIdx(i)}
                onMouseLeave={() => setHoverIdx(null)}
              />
              {(i === 0 || i === data.length - 1 || i % 3 === 0) && (
                <text
                  x={x + barW / 2}
                  y={height - 4}
                  textAnchor="middle"
                  fill="#8b93b0"
                  fontSize="10"
                  fontFamily="JetBrains Mono, monospace"
                >
                  {d.label.slice(5)}
                </text>
              )}
            </g>
          );
        })}
      </svg>
      {hovered && (
        <div className="absolute top-1 right-2 bg-[#0a0d14] border border-[#232b42] rounded px-2.5 py-1 text-xs font-mono tabular-nums text-[#e6ebff]">
          {hovered.label}: <span className="text-[#ffd23f]">{valueFormatter(hovered.value)}</span>
        </div>
      )}
    </div>
  );
}

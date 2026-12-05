import React, { useEffect, useState } from 'react';
import { Download } from 'lucide-react';
import { apiFetch } from '../lib/api';
import { LICENSE_PLANS, formatBRL, formatDateTimeRO, formatNumberBR } from '../../shared/rodapro';
import { StatusLabel } from '../components/ui';

interface FinanceResponse {
  summary: {
    totalLicenses: number;
    validSales: number;
    totalRevenueBrl: number;
    grossListBrl: number;
  };
  byPlan: Array<{ plan: string; qty: number; revenue_brl: number }>;
  affiliates: Array<{
    id: string;
    name: string;
    code: string;
    commission_pct: number;
    sales_count: number;
    gross_sales_brl: number;
    commission_brl: number;
  }>;
  recentSales: Array<{
    id: string;
    key_prefix: string;
    plan: string;
    status: string;
    client_name: string | null;
    price_brl: number | null;
    discounted_price_brl: number | null;
    affiliate_name: string | null;
    created_at: string;
  }>;
}

export function FinanceiroPage({
  onToast,
}: {
  onToast: (type: 'success' | 'error' | 'info', text: string) => void;
}) {
  const [data, setData] = useState<FinanceResponse | null>(null);

  useEffect(() => {
    apiFetch<FinanceResponse>('/api/admin/financeiro')
      .then(setData)
      .catch((err) =>
        onToast('error', err instanceof Error ? err.message : 'Erro ao carregar financeiro.')
      );
  }, []);

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h2 className="text-lg font-bold text-[#e6ebff] font-display">
            Financeiro, Vendas e Comissões
          </h2>
          <p className="text-xs text-[#8b93b0] mt-0.5">
            Receita consolidada de licenças RodaPro 2.0 e repasse por afiliado/revendedor
          </p>
        </div>
        <a
          href="/api/admin/licenses/export"
          className="inline-flex items-center gap-1.5 px-3.5 py-2 rounded-lg border border-[#232b42] bg-[#141a2a] hover:border-[#ffd23f] text-xs font-medium text-[#e6ebff]"
        >
          <Download className="w-3.5 h-3.5" />
          <span>Exportar Vendas CSV</span>
        </a>
      </div>

      {/* KPIs */}
      <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
        <div className="bg-[#141a2a] border border-[#232b42] rounded-xl p-5">
          <p className="text-xs text-[#8b93b0]">Receita Líquida (Licenças)</p>
          <p className="text-2xl font-bold font-mono tabular-nums text-[#25D366] mt-2">
            {data ? formatBRL(data.summary.totalRevenueBrl) : '—'}
          </p>
        </div>
        <div className="bg-[#141a2a] border border-[#232b42] rounded-xl p-5">
          <p className="text-xs text-[#8b93b0]">Valor de Tabela Bruto</p>
          <p className="text-2xl font-bold font-mono tabular-nums text-[#e6ebff] mt-2">
            {data ? formatBRL(data.summary.grossListBrl) : '—'}
          </p>
        </div>
        <div className="bg-[#141a2a] border border-[#232b42] rounded-xl p-5">
          <p className="text-xs text-[#8b93b0]">Vendas Válidas</p>
          <p className="text-2xl font-bold font-mono tabular-nums text-[#ffd23f] mt-2">
            {data ? data.summary.validSales : '—'}
          </p>
        </div>
        <div className="bg-[#141a2a] border border-[#232b42] rounded-xl p-5">
          <p className="text-xs text-[#8b93b0]">Chaves Emitidas (Total)</p>
          <p className="text-2xl font-bold font-mono tabular-nums text-[#4a9eff] mt-2">
            {data ? data.summary.totalLicenses : '—'}
          </p>
        </div>
      </div>

      <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
        {/* Por Plano */}
        <div className="bg-[#141a2a] border border-[#232b42] rounded-xl overflow-hidden">
          <div className="px-5 py-3.5 border-b border-[#232b42] text-sm font-semibold">
            Receita por Plano
          </div>
          <table className="w-full text-left border-collapse text-xs">
            <thead>
              <tr className="border-b border-[#232b42] text-[#8b93b0] bg-[#0f1422]">
                <th className="py-2.5 px-4">Plano</th>
                <th className="py-2.5 px-4 text-right">Qtd</th>
                <th className="py-2.5 px-4 text-right">Receita</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-[#232b42]">
              {(data?.byPlan || []).map((row) => {
                const meta = LICENSE_PLANS.find((p) => p.id === row.plan);
                return (
                  <tr key={row.plan}>
                    <td className="py-2.5 px-4 text-[#e6ebff]">{meta?.label || row.plan}</td>
                    <td className="py-2.5 px-4 text-right font-mono tabular-nums">{row.qty}</td>
                    <td className="py-2.5 px-4 text-right font-mono tabular-nums text-[#25D366]">
                      {formatBRL(row.revenue_brl)}
                    </td>
                  </tr>
                );
              })}
            </tbody>
          </table>
        </div>

        {/* Afiliados */}
        <div className="bg-[#141a2a] border border-[#232b42] rounded-xl overflow-hidden">
          <div className="px-5 py-3.5 border-b border-[#232b42] text-sm font-semibold">
            Afiliados e Comissões
          </div>
          <table className="w-full text-left border-collapse text-xs">
            <thead>
              <tr className="border-b border-[#232b42] text-[#8b93b0] bg-[#0f1422]">
                <th className="py-2.5 px-4">Parceiro</th>
                <th className="py-2.5 px-4 text-right">Vendas</th>
                <th className="py-2.5 px-4 text-right">Comissão %</th>
                <th className="py-2.5 px-4 text-right">Repasse</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-[#232b42]">
              {(data?.affiliates || []).map((af) => (
                <tr key={af.id}>
                  <td className="py-2.5 px-4">
                    <p className="text-[#e6ebff] font-medium">{af.name}</p>
                    <p className="font-mono text-[11px] text-[#8b93b0]">{af.code}</p>
                  </td>
                  <td className="py-2.5 px-4 text-right font-mono tabular-nums">
                    {af.sales_count}
                  </td>
                  <td className="py-2.5 px-4 text-right font-mono tabular-nums">
                    {formatNumberBR(af.commission_pct, 0)}%
                  </td>
                  <td className="py-2.5 px-4 text-right font-mono tabular-nums text-[#ffd23f]">
                    {formatBRL(af.commission_brl)}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </div>

      {/* Recent Sales */}
      <div className="bg-[#141a2a] border border-[#232b42] rounded-xl overflow-hidden">
        <div className="px-5 py-3.5 border-b border-[#232b42] text-sm font-semibold">
          Últimas Licenças Comercializadas
        </div>
        <div className="overflow-x-auto">
          <table className="w-full text-left border-collapse text-xs">
            <thead>
              <tr className="border-b border-[#232b42] text-[#8b93b0] bg-[#0f1422]">
                <th className="py-2.5 px-4">Prefixo</th>
                <th className="py-2.5 px-4">Cliente</th>
                <th className="py-2.5 px-4">Afiliado</th>
                <th className="py-2.5 px-4">Status</th>
                <th className="py-2.5 px-4 text-right">Valor</th>
                <th className="py-2.5 px-4 text-right">Data</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-[#232b42]">
              {(data?.recentSales || []).map((s) => (
                <tr key={s.id}>
                  <td className="py-2.5 px-4 font-mono text-[#ffd23f]">{s.key_prefix}</td>
                  <td className="py-2.5 px-4 text-[#e6ebff]">{s.client_name || '—'}</td>
                  <td className="py-2.5 px-4 text-[#8b93b0]">{s.affiliate_name || 'Direta'}</td>
                  <td className="py-2.5 px-4">
                    <StatusLabel
                      tone={s.status === 'active' ? 'green' : s.status === 'revoked' ? 'red' : 'blue'}
                      label={s.status}
                    />
                  </td>
                  <td className="py-2.5 px-4 text-right font-mono tabular-nums text-[#25D366]">
                    {formatBRL(s.discounted_price_brl ?? s.price_brl ?? 0)}
                  </td>
                  <td className="py-2.5 px-4 text-right font-mono text-[#8b93b0] whitespace-nowrap">
                    {formatDateTimeRO(s.created_at)}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </div>
    </div>
  );
}

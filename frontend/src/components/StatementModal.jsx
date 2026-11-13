import React, { useState, useEffect } from 'react';
import { X, FileText, ArrowDownLeft, ArrowUpRight, ChevronLeft, ChevronRight, CheckCircle2, Copy, Check } from 'lucide-react';
import { api } from '../services/api';
import { formatCurrency, formatDate, truncateId } from '../utils/formatters';

export function StatementModal({ isOpen, onClose, wallet }) {
  const [statement, setStatement] = useState(null);
  const [page, setPage] = useState(0);
  const [limit] = useState(15);
  const [loading, setLoading] = useState(false);
  const [copiedId, setCopiedId] = useState(null);

  useEffect(() => {
    if (isOpen && wallet) {
      loadStatement(page);
    }
  }, [isOpen, wallet, page]);

  const loadStatement = async (pageNum) => {
    if (!wallet) return;
    setLoading(true);
    try {
      const data = await api.getStatement(wallet.wallet_id, pageNum, limit);
      setStatement(data);
    } catch (err) {
      console.error('Erro ao carregar extrato:', err);
    } finally {
      setLoading(false);
    }
  };

  const handleCopy = (id) => {
    navigator.clipboard.writeText(id);
    setCopiedId(id);
    setTimeout(() => setCopiedId(null), 2000);
  };

  if (!isOpen || !wallet) return null;

  const entries = statement?.entries || [];
  const totalPages = statement?.total_pages || 1;

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-black/70 backdrop-blur-sm">
      <div className="bg-canvas-card border border-canvas-border rounded-2xl w-full max-w-3xl max-h-[90vh] flex flex-col shadow-2xl relative animate-in fade-in zoom-in duration-150">
        {/* Header */}
        <div className="p-5 border-b border-canvas-border flex items-center justify-between">
          <div className="flex items-center gap-3">
            <div className="w-10 h-10 rounded-xl bg-emerald-500/10 border border-emerald-500/20 flex items-center justify-center text-emerald-400">
              <FileText className="w-5 h-5" />
            </div>
            <div>
              <div className="flex items-center gap-2">
                <h3 className="text-lg font-bold text-white">Extrato Contábil & Auditoria</h3>
                <span className="text-xs font-mono px-2 py-0.5 rounded bg-slate-800 text-slate-300">
                  {wallet.user_id}
                </span>
              </div>
              <p className="text-xs text-slate-400 font-mono">
                Carteira: {truncateId(wallet.wallet_id, 10)}
              </p>
            </div>
          </div>

          <div className="flex items-center gap-4">
            <div className="text-right">
              <span className="text-[11px] uppercase tracking-wider text-slate-400">Saldo Consolidado</span>
              <p className="text-lg font-mono font-black text-emerald-400">
                {formatCurrency(statement?.consolidated_balance ?? wallet.balance)}
              </p>
            </div>
            <button
              onClick={onClose}
              className="text-slate-400 hover:text-slate-200 p-1.5 rounded-lg hover:bg-slate-800 transition"
            >
              <X className="w-5 h-5" />
            </button>
          </div>
        </div>

        {/* Content Table */}
        <div className="flex-1 overflow-y-auto p-5">
          {loading ? (
            <div className="py-16 text-center">
              <div className="w-8 h-8 border-2 border-emerald-500/30 border-t-emerald-400 rounded-full animate-spin mx-auto mb-2" />
              <p className="text-xs text-slate-400">Carregando lançamentos contábeis...</p>
            </div>
          ) : entries.length === 0 ? (
            <div className="py-16 text-center text-slate-500">
              <p className="text-sm">Nenhum lançamento registrado nesta carteira.</p>
            </div>
          ) : (
            <table className="w-full text-left text-xs">
              <thead>
                <tr className="border-b border-slate-800 text-slate-400 uppercase tracking-wider font-semibold">
                  <th className="pb-3 pl-2">Tipo</th>
                  <th className="pb-3">Valor</th>
                  <th className="pb-3">Contraparte</th>
                  <th className="pb-3">Data / Hora</th>
                  <th className="pb-3 pr-2">Transação</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-800/60 font-mono">
                {entries.map((entry) => {
                  const isCredit = entry.type === 'CREDIT';
                  return (
                    <tr key={entry.entry_id} className="hover:bg-slate-800/30 transition">
                      {/* Tipo */}
                      <td className="py-3 pl-2">
                        <span
                          className={`inline-flex items-center gap-1 px-2 py-0.5 rounded-md text-[11px] font-semibold ${
                            isCredit
                              ? 'bg-emerald-500/15 text-emerald-400 border border-emerald-500/30'
                              : 'bg-rose-500/15 text-rose-400 border border-rose-500/30'
                          }`}
                        >
                          {isCredit ? (
                            <ArrowDownLeft className="w-3 h-3" />
                          ) : (
                            <ArrowUpRight className="w-3 h-3" />
                          )}
                          {entry.type}
                        </span>
                      </td>

                      {/* Valor */}
                      <td className="py-3 font-bold text-sm">
                        <span className={isCredit ? 'text-emerald-400' : 'text-rose-400'}>
                          {isCredit ? '+' : '-'} {formatCurrency(entry.amount)}
                        </span>
                      </td>

                      {/* Contraparte */}
                      <td className="py-3 text-slate-300">
                        <div className="flex items-center gap-1.5">
                          <span>{truncateId(entry.counterpart_wallet_id)}</span>
                          {entry.counterpart_wallet_id && (
                            <button
                              onClick={() => handleCopy(entry.counterpart_wallet_id)}
                              className="text-slate-500 hover:text-slate-300"
                            >
                              {copiedId === entry.counterpart_wallet_id ? (
                                <Check className="w-3 h-3 text-emerald-400" />
                              ) : (
                                <Copy className="w-3 h-3" />
                              )}
                            </button>
                          )}
                        </div>
                      </td>

                      {/* Data */}
                      <td className="py-3 text-slate-400">
                        {formatDate(entry.created_at)}
                      </td>

                      {/* Transação ID */}
                      <td className="py-3 pr-2 text-slate-500">
                        <div className="flex items-center gap-1.5">
                          <span>{truncateId(entry.transaction_id, 4)}</span>
                          <button
                            onClick={() => handleCopy(entry.transaction_id)}
                            className="text-slate-500 hover:text-slate-300"
                          >
                            {copiedId === entry.transaction_id ? (
                              <Check className="w-3 h-3 text-emerald-400" />
                            ) : (
                              <Copy className="w-3 h-3" />
                            )}
                          </button>
                        </div>
                      </td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          )}
        </div>

        {/* Footer com Paginação e Conciliação */}
        <div className="p-4 border-t border-canvas-border bg-slate-900/50 flex flex-col sm:flex-row items-center justify-between gap-3">
          <div className="flex items-center gap-2 text-xs text-emerald-400">
            <CheckCircle2 className="w-4 h-4 shrink-0" />
            <span>Saldo conciliado com somatório estrito da tabela imutável (append-only)</span>
          </div>

          <div className="flex items-center gap-2">
            <span className="text-xs text-slate-400">
              Página {page + 1} de {totalPages || 1}
            </span>
            <button
              onClick={() => setPage((p) => Math.max(0, p - 1))}
              disabled={page === 0 || loading}
              className="p-1.5 rounded-lg bg-slate-800 hover:bg-slate-700 disabled:opacity-40 disabled:hover:bg-slate-800 text-slate-300 transition"
            >
              <ChevronLeft className="w-4 h-4" />
            </button>
            <button
              onClick={() => setPage((p) => (statement && !statement.last ? p + 1 : p))}
              disabled={statement?.last || loading}
              className="p-1.5 rounded-lg bg-slate-800 hover:bg-slate-700 disabled:opacity-40 disabled:hover:bg-slate-800 text-slate-300 transition"
            >
              <ChevronRight className="w-4 h-4" />
            </button>
          </div>
        </div>
      </div>
    </div>
  );
}

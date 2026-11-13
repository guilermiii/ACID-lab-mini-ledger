import React, { useState, useEffect } from 'react';
import { X, Send, AlertCircle, RefreshCw, Key, ShieldCheck } from 'lucide-react';
import { api } from '../services/api';
import { parseCurrencyToCents, formatCurrency, generateUUID } from '../utils/formatters';

export function TransferModal({ isOpen, onClose, onSuccess, initialSource, initialTarget, wallets }) {
  const [sourceId, setSourceId] = useState('');
  const [targetId, setTargetId] = useState('');
  const [amountStr, setAmountStr] = useState('50,00');
  const [idempotencyKey, setIdempotencyKey] = useState(generateUUID());
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState(null);

  const userWallets = wallets.filter(w => w.user_id !== 'SYSTEM');

  useEffect(() => {
    if (initialSource) {
      setSourceId(initialSource.wallet_id);
    } else if (userWallets.length > 0) {
      setSourceId(userWallets[0].wallet_id);
    }

    if (initialTarget) {
      setTargetId(initialTarget.wallet_id);
    } else if (userWallets.length > 1) {
      setTargetId(userWallets[1].wallet_id);
    }
    setIdempotencyKey(generateUUID());
  }, [initialSource, initialTarget, wallets, isOpen]);

  if (!isOpen) return null;

  const handleRegenerateKey = () => {
    setIdempotencyKey(generateUUID());
  };

  const handleSubmit = async (e) => {
    e.preventDefault();
    const cents = parseCurrencyToCents(amountStr);

    if (!sourceId || !targetId) {
      setError('Selecione as carteiras de origem e destino.');
      return;
    }
    if (sourceId === targetId) {
      setError('A carteira de origem deve ser diferente da carteira de destino.');
      return;
    }
    if (cents <= 0) {
      setError('O valor da transferência deve ser maior que zero.');
      return;
    }
    if (!idempotencyKey.trim()) {
      setError('O cabeçalho Idempotency-Key é obrigatório.');
      return;
    }

    const sourceWallet = wallets.find(w => w.wallet_id === sourceId);
    if (sourceWallet && sourceWallet.balance < cents) {
      setError(`Saldo insuficiente na carteira de origem (${formatCurrency(sourceWallet.balance)} disponível).`);
      return;
    }

    setLoading(true);
    setError(null);
    try {
      await api.transfer({
        sourceWalletId: sourceId,
        targetWalletId: targetId,
        amount: cents,
        idempotencyKey: idempotencyKey.trim(),
      });
      onSuccess();
      onClose();
    } catch (err) {
      setError(err.problemDetail?.detail || err.message || 'Erro ao realizar transferência');
    } finally {
      setLoading(false);
    }
  };

  const sourceWallet = wallets.find(w => w.wallet_id === sourceId);
  const targetWallet = wallets.find(w => w.wallet_id === targetId);

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-black/70 backdrop-blur-sm">
      <div className="bg-canvas-card border border-canvas-border rounded-2xl w-full max-w-lg p-6 shadow-2xl relative animate-in fade-in zoom-in duration-150">
        <button
          onClick={onClose}
          className="absolute top-4 right-4 text-slate-400 hover:text-slate-200 p-1 rounded-lg hover:bg-slate-800 transition"
        >
          <X className="w-5 h-5" />
        </button>

        <div className="flex items-center gap-3 mb-5">
          <div className="w-10 h-10 rounded-xl bg-cyan-500/10 border border-cyan-500/20 flex items-center justify-center text-cyan-400">
            <Send className="w-5 h-5" />
          </div>
          <div>
            <h3 className="text-lg font-bold text-white">Transferência P2P Atômica</h3>
            <p className="text-xs text-slate-400">Bloqueio pessimista ordenado e idempotência estrita</p>
          </div>
        </div>

        {error && (
          <div className="mb-4 p-3 rounded-xl bg-rose-500/10 border border-rose-500/20 flex items-start gap-2.5 text-rose-300 text-xs">
            <AlertCircle className="w-4 h-4 text-rose-400 shrink-0 mt-0.5" />
            <span>{error}</span>
          </div>
        )}

        <form onSubmit={handleSubmit} className="space-y-4">
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
            {/* Origem */}
            <div>
              <label className="block text-xs font-medium text-slate-300 mb-1.5">
                Carteira de Origem (Débito)
              </label>
              <select
                value={sourceId}
                onChange={(e) => setSourceId(e.target.value)}
                className="w-full px-3 py-2 rounded-xl bg-slate-900 border border-slate-700/80 text-white text-xs sm:text-sm focus:outline-none focus:border-cyan-500 transition"
                required
              >
                {userWallets.map((w) => (
                  <option key={w.wallet_id} value={w.wallet_id}>
                    {w.user_id} ({formatCurrency(w.balance)})
                  </option>
                ))}
              </select>
              {sourceWallet && (
                <p className="text-[11px] text-emerald-400 mt-1 font-mono">
                  Disponível: {formatCurrency(sourceWallet.balance)}
                </p>
              )}
            </div>

            {/* Destino */}
            <div>
              <label className="block text-xs font-medium text-slate-300 mb-1.5">
                Carteira de Destino (Crédito)
              </label>
              <select
                value={targetId}
                onChange={(e) => setTargetId(e.target.value)}
                className="w-full px-3 py-2 rounded-xl bg-slate-900 border border-slate-700/80 text-white text-xs sm:text-sm focus:outline-none focus:border-cyan-500 transition"
                required
              >
                {userWallets.map((w) => (
                  <option key={w.wallet_id} value={w.wallet_id}>
                    {w.user_id} ({formatCurrency(w.balance)})
                  </option>
                ))}
              </select>
              {targetWallet && (
                <p className="text-[11px] text-slate-400 mt-1 font-mono">
                  Atual: {formatCurrency(targetWallet.balance)}
                </p>
              )}
            </div>
          </div>

          {/* Valor */}
          <div>
            <label className="block text-xs font-medium text-slate-300 mb-1.5">
              Valor da Transferência (R$)
            </label>
            <div className="relative">
              <span className="absolute left-3.5 top-1/2 -translate-y-1/2 text-slate-500 text-sm font-semibold">
                R$
              </span>
              <input
                type="text"
                value={amountStr}
                onChange={(e) => setAmountStr(e.target.value)}
                placeholder="50,00"
                className="w-full pl-10 pr-3.5 py-2.5 rounded-xl bg-slate-900 border border-slate-700/80 text-white font-mono text-base focus:outline-none focus:border-cyan-500 transition"
                required
              />
            </div>
          </div>

          {/* Idempotency Key */}
          <div>
            <div className="flex items-center justify-between mb-1.5">
              <label className="text-xs font-medium text-slate-300 flex items-center gap-1.5">
                <Key className="w-3.5 h-3.5 text-amber-400" />
                <span>Idempotency-Key (Header HTTP)</span>
              </label>
              <button
                type="button"
                onClick={handleRegenerateKey}
                className="text-[11px] text-cyan-400 hover:text-cyan-300 flex items-center gap-1"
              >
                <RefreshCw className="w-3 h-3" />
                <span>Gerar Nova Chave</span>
              </button>
            </div>
            <input
              type="text"
              value={idempotencyKey}
              onChange={(e) => setIdempotencyKey(e.target.value)}
              className="w-full px-3.5 py-2 rounded-xl bg-slate-900 border border-slate-700/80 text-white font-mono text-xs focus:outline-none focus:border-cyan-500 transition"
              required
            />
            <p className="text-[10px] text-slate-500 mt-1">
              Garante que retransmissões de rede não causem duplo débito no banco de dados.
            </p>
          </div>

          <div className="p-3 rounded-xl bg-slate-900/60 border border-slate-800 text-[11px] text-slate-400 flex items-start gap-2">
            <ShieldCheck className="w-4 h-4 text-cyan-400 shrink-0 mt-0.5" />
            <span>
              Prevenção de Deadlock: Os bloqueios <code className="text-slate-300">SELECT ... FOR UPDATE</code> são adquiridos na ordem determinística <code className="text-cyan-300">ORDER BY wallet_id ASC</code>.
            </span>
          </div>

          <div className="pt-2 flex justify-end gap-3">
            <button
              type="button"
              onClick={onClose}
              disabled={loading}
              className="px-4 py-2 rounded-xl bg-slate-800 hover:bg-slate-700 text-slate-300 text-sm font-medium transition"
            >
              Cancelar
            </button>
            <button
              type="submit"
              disabled={loading}
              className="px-5 py-2 rounded-xl bg-cyan-600 hover:bg-cyan-500 text-white text-sm font-semibold shadow-md shadow-cyan-950 transition flex items-center gap-2"
            >
              {loading ? (
                <>
                  <span className="w-4 h-4 border-2 border-white/30 border-t-white rounded-full animate-spin" />
                  <span>Transferindo...</span>
                </>
              ) : (
                'Executar Transferência'
              )}
            </button>
          </div>
        </form>
      </div>
    </div>
  );
}

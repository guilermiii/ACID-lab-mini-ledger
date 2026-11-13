import React, { useState, useEffect } from 'react';
import { X, ArrowDownLeft, AlertCircle, Info } from 'lucide-react';
import { api } from '../services/api';
import { parseCurrencyToCents, formatCurrency } from '../utils/formatters';

export function DepositModal({ isOpen, onClose, onSuccess, initialWallet, wallets }) {
  const [targetWalletId, setTargetWalletId] = useState('');
  const [amountStr, setAmountStr] = useState('100,00');
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState(null);

  const availableWallets = wallets.filter(w => w.user_id !== 'SYSTEM');

  useEffect(() => {
    if (initialWallet) {
      setTargetWalletId(initialWallet.wallet_id);
    } else if (availableWallets.length > 0) {
      setTargetWalletId(availableWallets[0].wallet_id);
    }
  }, [initialWallet, wallets]);

  if (!isOpen) return null;

  const handleSubmit = async (e) => {
    e.preventDefault();
    const cents = parseCurrencyToCents(amountStr);

    if (!targetWalletId) {
      setError('Selecione uma carteira de destino.');
      return;
    }
    if (cents <= 0) {
      setError('O valor do aporte deve ser maior que zero.');
      return;
    }

    setLoading(true);
    setError(null);
    try {
      await api.deposit(targetWalletId, cents);
      onSuccess();
      onClose();
    } catch (err) {
      setError(err.problemDetail?.detail || err.message || 'Erro ao realizar aporte');
    } finally {
      setLoading(false);
    }
  };

  const selectedWallet = wallets.find(w => w.wallet_id === targetWalletId);

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-black/70 backdrop-blur-sm">
      <div className="bg-canvas-card border border-canvas-border rounded-2xl w-full max-w-md p-6 shadow-2xl relative animate-in fade-in zoom-in duration-150">
        <button
          onClick={onClose}
          className="absolute top-4 right-4 text-slate-400 hover:text-slate-200 p-1 rounded-lg hover:bg-slate-800 transition"
        >
          <X className="w-5 h-5" />
        </button>

        <div className="flex items-center gap-3 mb-5">
          <div className="w-10 h-10 rounded-xl bg-emerald-500/10 border border-emerald-500/20 flex items-center justify-center text-emerald-400">
            <ArrowDownLeft className="w-5 h-5" />
          </div>
          <div>
            <h3 className="text-lg font-bold text-white">Aporte de Saldo (Cash-in)</h3>
            <p className="text-xs text-slate-400">Injeção primária via conta técnica SYSTEM_RESERVE</p>
          </div>
        </div>

        {error && (
          <div className="mb-4 p-3 rounded-xl bg-rose-500/10 border border-rose-500/20 flex items-start gap-2.5 text-rose-300 text-xs">
            <AlertCircle className="w-4 h-4 text-rose-400 shrink-0 mt-0.5" />
            <span>{error}</span>
          </div>
        )}

        <form onSubmit={handleSubmit} className="space-y-4">
          <div>
            <label className="block text-xs font-medium text-slate-300 mb-1.5">
              Carteira de Destino
            </label>
            <select
              value={targetWalletId}
              onChange={(e) => setTargetWalletId(e.target.value)}
              className="w-full px-3.5 py-2.5 rounded-xl bg-slate-900 border border-slate-700/80 text-white text-sm focus:outline-none focus:border-emerald-500 transition"
              required
            >
              {availableWallets.map((w) => (
                <option key={w.wallet_id} value={w.wallet_id}>
                  {w.user_id} &bull; Saldo: {formatCurrency(w.balance, w.asset_type)}
                </option>
              ))}
            </select>
            {selectedWallet && (
              <p className="text-[11px] font-mono text-slate-500 mt-1">
                UUID: {selectedWallet.wallet_id}
              </p>
            )}
          </div>

          <div>
            <label className="block text-xs font-medium text-slate-300 mb-1.5">
              Valor do Aporte (R$)
            </label>
            <div className="relative">
              <span className="absolute left-3.5 top-1/2 -translate-y-1/2 text-slate-500 text-sm font-semibold">
                R$
              </span>
              <input
                type="text"
                value={amountStr}
                onChange={(e) => setAmountStr(e.target.value)}
                placeholder="100,00"
                className="w-full pl-10 pr-3.5 py-2.5 rounded-xl bg-slate-900 border border-slate-700/80 text-white font-mono text-base focus:outline-none focus:border-emerald-500 transition"
                required
              />
            </div>
            <p className="text-[11px] text-slate-500 mt-1">
              Convertido para centavos inteiros:{' '}
              <span className="font-mono text-emerald-400">
                {parseCurrencyToCents(amountStr)} centavos
              </span>
            </p>
          </div>

          <div className="p-3 rounded-xl bg-slate-900/60 border border-slate-800 text-[11px] text-slate-400 flex items-start gap-2">
            <Info className="w-4 h-4 text-emerald-400 shrink-0 mt-0.5" />
            <span>
              O aporte gera dois lançamentos atômicos: <strong>Débito</strong> na conta <code className="text-slate-300">SYSTEM_RESERVE</code> e <strong>Crédito</strong> na carteira do usuário. A soma algébrica permanece estritamente zero.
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
              className="px-5 py-2 rounded-xl bg-emerald-600 hover:bg-emerald-500 text-white text-sm font-semibold shadow-md shadow-emerald-950 transition flex items-center gap-2"
            >
              {loading ? (
                <>
                  <span className="w-4 h-4 border-2 border-white/30 border-t-white rounded-full animate-spin" />
                  <span>Processando...</span>
                </>
              ) : (
                'Confirmar Aporte'
              )}
            </button>
          </div>
        </form>
      </div>
    </div>
  );
}

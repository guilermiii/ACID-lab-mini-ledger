import React, { useState } from 'react';
import { Plus, ArrowDownLeft, Send, FileText, Copy, Check, User, ShieldAlert } from 'lucide-react';
import { formatCurrency, truncateId } from '../utils/formatters';

export function WalletList({
  wallets,
  onOpenCreate,
  onOpenDeposit,
  onOpenTransfer,
  onOpenStatement,
}) {
  const [copiedId, setCopiedId] = useState(null);

  const handleCopy = (id) => {
    navigator.clipboard.writeText(id);
    setCopiedId(id);
    setTimeout(() => setCopiedId(null), 2000);
  };

  const userWallets = wallets.filter(w => w.user_id !== 'SYSTEM');
  const systemWallet = wallets.find(w => w.user_id === 'SYSTEM');

  return (
    <div className="space-y-6">
      {/* Header com Ação de Nova Carteira */}
      <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4">
        <div>
          <h2 className="text-xl font-bold text-white tracking-tight">Carteiras Digitais</h2>
          <p className="text-xs sm:text-sm text-slate-400">
            Gerenciamento de contas de usuários com controle estrito de saldo e concorrência
          </p>
        </div>
        <div className="flex items-center gap-2">
          <button
            onClick={() => onOpenDeposit(null)}
            className="flex items-center gap-1.5 px-3 py-2 rounded-lg bg-slate-800 hover:bg-slate-700 text-xs sm:text-sm font-medium text-slate-200 border border-slate-700 transition"
          >
            <ArrowDownLeft className="w-4 h-4 text-emerald-400" />
            <span>Aporte (Cash-in)</span>
          </button>
          <button
            onClick={() => onOpenTransfer(null, null)}
            className="flex items-center gap-1.5 px-3 py-2 rounded-lg bg-slate-800 hover:bg-slate-700 text-xs sm:text-sm font-medium text-slate-200 border border-slate-700 transition"
          >
            <Send className="w-4 h-4 text-cyan-400" />
            <span>Transferir P2P</span>
          </button>
          <button
            onClick={onOpenCreate}
            className="flex items-center gap-1.5 px-3.5 py-2 rounded-lg bg-emerald-600 hover:bg-emerald-500 text-xs sm:text-sm font-semibold text-white shadow-md shadow-emerald-900/30 transition"
          >
            <Plus className="w-4 h-4" />
            <span>Nova Carteira</span>
          </button>
        </div>
      </div>

      {/* Grid de Carteiras de Usuários */}
      {userWallets.length === 0 ? (
        <div className="border border-dashed border-slate-800 rounded-2xl p-12 text-center bg-slate-900/30">
          <User className="w-12 h-12 text-slate-600 mx-auto mb-3" />
          <h3 className="text-base font-semibold text-slate-300">Nenhuma carteira de usuário encontrada</h3>
          <p className="text-sm text-slate-500 mt-1 mb-4">
            Crie a primeira carteira ou utilize os laboratórios de teste para inicializar o ambiente.
          </p>
          <button
            onClick={onOpenCreate}
            className="inline-flex items-center gap-2 px-4 py-2 rounded-lg bg-emerald-600 hover:bg-emerald-500 text-sm font-medium text-white transition shadow-sm"
          >
            <Plus className="w-4 h-4" />
            <span>Criar Primeira Carteira</span>
          </button>
        </div>
      ) : (
        <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-5">
          {userWallets.map((wallet) => (
            <div
              key={wallet.wallet_id}
              className="bg-canvas-card border border-canvas-border hover:border-slate-700 transition-all rounded-2xl p-5 shadow-sm hover:shadow-md flex flex-col justify-between group"
            >
              <div>
                {/* Header do Card */}
                <div className="flex items-start justify-between">
                  <div className="flex items-center gap-3">
                    <div className="w-10 h-10 rounded-xl bg-gradient-to-tr from-slate-800 to-slate-700 border border-slate-600/50 flex items-center justify-center font-bold text-slate-200">
                      {wallet.user_id?.charAt(0).toUpperCase()}
                    </div>
                    <div>
                      <h4 className="font-semibold text-white tracking-tight">{wallet.user_id}</h4>
                      <div className="flex items-center gap-1.5 mt-0.5">
                        <span className="text-[11px] font-mono text-slate-400">
                          {truncateId(wallet.wallet_id)}
                        </span>
                        <button
                          onClick={() => handleCopy(wallet.wallet_id)}
                          title="Copiar UUID"
                          className="text-slate-500 hover:text-slate-300 transition"
                        >
                          {copiedId === wallet.wallet_id ? (
                            <Check className="w-3 h-3 text-emerald-400" />
                          ) : (
                            <Copy className="w-3 h-3" />
                          )}
                        </button>
                      </div>
                    </div>
                  </div>

                  <span className="px-2 py-0.5 text-[11px] font-semibold rounded-full bg-emerald-500/10 text-emerald-400 border border-emerald-500/20">
                    {wallet.asset_type || 'BRL'}
                  </span>
                </div>

                {/* Saldo */}
                <div className="mt-6 mb-4">
                  <p className="text-xs uppercase tracking-wider text-slate-400 font-medium">Saldo Disponível</p>
                  <p className="text-2xl font-black text-white font-mono mt-0.5 tracking-tight">
                    {formatCurrency(wallet.balance, wallet.asset_type)}
                  </p>
                </div>
              </div>

              {/* Botões de Ação */}
              <div className="pt-4 border-t border-slate-800/80 grid grid-cols-3 gap-2">
                <button
                  onClick={() => onOpenDeposit(wallet)}
                  className="flex items-center justify-center gap-1 px-2.5 py-1.5 rounded-lg bg-slate-800 hover:bg-slate-700/80 text-xs font-medium text-emerald-300 transition"
                >
                  <ArrowDownLeft className="w-3.5 h-3.5" />
                  <span>Aporte</span>
                </button>
                <button
                  onClick={() => onOpenTransfer(wallet, null)}
                  className="flex items-center justify-center gap-1 px-2.5 py-1.5 rounded-lg bg-slate-800 hover:bg-slate-700/80 text-xs font-medium text-cyan-300 transition"
                >
                  <Send className="w-3.5 h-3.5" />
                  <span>Transferir</span>
                </button>
                <button
                  onClick={() => onOpenStatement(wallet)}
                  className="flex items-center justify-center gap-1 px-2.5 py-1.5 rounded-lg bg-slate-800 hover:bg-slate-700/80 text-xs font-medium text-slate-300 transition"
                >
                  <FileText className="w-3.5 h-3.5" />
                  <span>Extrato</span>
                </button>
              </div>
            </div>
          ))}
        </div>
      )}

      {/* Card da Conta Técnica SYSTEM_RESERVE */}
      {systemWallet && (
        <div className="mt-8 border border-slate-800/80 bg-slate-900/40 rounded-xl p-4 flex flex-col sm:flex-row items-start sm:items-center justify-between gap-4">
          <div className="flex items-center gap-3">
            <div className="w-9 h-9 rounded-lg bg-indigo-500/10 border border-indigo-500/20 flex items-center justify-center text-indigo-400">
              <ShieldAlert className="w-5 h-5" />
            </div>
            <div>
              <div className="flex items-center gap-2">
                <span className="font-semibold text-sm text-slate-200">Conta Reserva do Sistema</span>
                <span className="text-[10px] font-mono px-2 py-0.5 rounded bg-slate-800 text-slate-400">
                  SYSTEM_RESERVE
                </span>
              </div>
              <p className="text-xs text-slate-500 font-mono">
                UUID: {systemWallet.wallet_id} &bull; Emissão primária de liquidez (Partidas Dobradas)
              </p>
            </div>
          </div>

          <div className="flex items-center gap-4">
            <div className="text-right">
              <span className="text-[11px] uppercase tracking-wider text-slate-500">Saldo Técnico</span>
              <p className="text-sm font-mono font-bold text-slate-300">
                {formatCurrency(systemWallet.balance)}
              </p>
            </div>
            <button
              onClick={() => onOpenStatement(systemWallet)}
              className="px-3 py-1.5 rounded-lg bg-slate-800 hover:bg-slate-700 text-xs font-medium text-slate-300 transition"
            >
              Extrato do Sistema
            </button>
          </div>
        </div>
      )}
    </div>
  );
}

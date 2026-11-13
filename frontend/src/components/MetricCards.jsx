import React from 'react';
import { Wallet, Scale, ArrowLeftRight, Shield } from 'lucide-react';
import { formatCurrency } from '../utils/formatters';

export function MetricCards({ wallets }) {
  // Usuários regulares (exclui SYSTEM)
  const userWallets = wallets.filter(w => w.user_id !== 'SYSTEM');
  const systemWallet = wallets.find(w => w.user_id === 'SYSTEM');

  // Total de saldo circulante
  const totalUserBalance = userWallets.reduce((acc, curr) => acc + (Number(curr.balance) || 0), 0);
  const systemBalance = Number(systemWallet?.balance) || 0;

  // No modelo partidas dobradas com SYSTEM_RESERVE:
  // Saldo Usuários + Saldo Sistema deve somar exatamente ZERO
  const netLedgerSum = totalUserBalance + systemBalance;
  const isAlgebraicallyBalanced = netLedgerSum === 0;

  return (
    <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4 mb-8">
      {/* Total Carteiras */}
      <div className="bg-canvas-card border border-canvas-border rounded-xl p-4 shadow-sm relative overflow-hidden">
        <div className="flex items-center justify-between">
          <div>
            <p className="text-xs font-medium text-slate-400 uppercase tracking-wider">Carteiras Ativas</p>
            <p className="text-2xl font-extrabold text-white mt-1">{userWallets.length}</p>
          </div>
          <div className="w-10 h-10 rounded-lg bg-emerald-500/10 border border-emerald-500/20 flex items-center justify-center text-emerald-400">
            <Wallet className="w-5 h-5" />
          </div>
        </div>
        <div className="mt-3 flex items-center text-xs text-slate-400">
          <span className="text-emerald-400 font-medium">Contas Digitais</span>
          <span className="mx-1.5">&bull;</span>
          <span>1 por ativo/usuário</span>
        </div>
      </div>

      {/* Saldo Circulante */}
      <div className="bg-canvas-card border border-canvas-border rounded-xl p-4 shadow-sm relative overflow-hidden">
        <div className="flex items-center justify-between">
          <div>
            <p className="text-xs font-medium text-slate-400 uppercase tracking-wider">Liquidez Circulante</p>
            <p className="text-2xl font-extrabold text-emerald-400 mt-1 font-mono">
              {formatCurrency(totalUserBalance)}
            </p>
          </div>
          <div className="w-10 h-10 rounded-lg bg-teal-500/10 border border-teal-500/20 flex items-center justify-center text-teal-400">
            <ArrowLeftRight className="w-5 h-5" />
          </div>
        </div>
        <div className="mt-3 flex items-center text-xs text-slate-400">
          <span>Soma de todas as carteiras</span>
        </div>
      </div>

      {/* Conta Reserva Técnica */}
      <div className="bg-canvas-card border border-canvas-border rounded-xl p-4 shadow-sm relative overflow-hidden">
        <div className="flex items-center justify-between">
          <div>
            <p className="text-xs font-medium text-slate-400 uppercase tracking-wider">Conta Técnica (Reserva)</p>
            <p className="text-2xl font-extrabold text-slate-200 mt-1 font-mono">
              {formatCurrency(systemBalance)}
            </p>
          </div>
          <div className="w-10 h-10 rounded-lg bg-indigo-500/10 border border-indigo-500/20 flex items-center justify-center text-indigo-400">
            <Scale className="w-5 h-5" />
          </div>
        </div>
        <div className="mt-3 flex items-center text-xs text-slate-400">
          <span className="font-mono text-[11px] text-slate-500">SYSTEM_RESERVE</span>
        </div>
      </div>

      {/* Invariante Contábil */}
      <div className="bg-canvas-card border border-canvas-border rounded-xl p-4 shadow-sm relative overflow-hidden">
        <div className="flex items-center justify-between">
          <div>
            <p className="text-xs font-medium text-slate-400 uppercase tracking-wider">Invariante Contábil</p>
            <div className="flex items-center gap-1.5 mt-1">
              <span className={`text-xl font-bold font-mono ${isAlgebraicallyBalanced ? 'text-emerald-400' : 'text-rose-400'}`}>
                &Sigma; = {formatCurrency(netLedgerSum)}
              </span>
            </div>
          </div>
          <div className={`w-10 h-10 rounded-lg border flex items-center justify-center ${
            isAlgebraicallyBalanced
              ? 'bg-emerald-500/10 border-emerald-500/20 text-emerald-400'
              : 'bg-rose-500/10 border-rose-500/20 text-rose-400'
          }`}>
            <Shield className="w-5 h-5" />
          </div>
        </div>
        <div className="mt-3 flex items-center text-xs">
          <span className={`font-medium ${isAlgebraicallyBalanced ? 'text-emerald-400' : 'text-rose-400'}`}>
            {isAlgebraicallyBalanced ? 'Partidas Dobradas Balanceadas (0)' : 'Divergência Contábil Detectada'}
          </span>
        </div>
      </div>
    </div>
  );
}

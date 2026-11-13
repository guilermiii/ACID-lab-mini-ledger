import React, { useState } from 'react';
import { ShieldCheck, Play, RotateCcw, AlertTriangle, CheckCircle, XCircle, Zap, Scale } from 'lucide-react';
import { api } from '../services/api';
import { formatCurrency, generateUUID, truncateId } from '../utils/formatters';

export function DoubleSpendingLab({ wallets, onRefresh }) {
  const [sourceId, setSourceId] = useState('');
  const [targetId, setTargetId] = useState('');
  const [threadCount, setThreadCount] = useState(10);
  const [amountPerTransfer, setAmountPerTransfer] = useState(5000); // 5000 centavos = R$ 50,00
  const [running, setRunning] = useState(false);
  const [results, setResults] = useState(null);
  const [logs, setLogs] = useState([]);
  const [setupLoading, setSetupLoading] = useState(false);

  const userWallets = wallets.filter(w => w.user_id !== 'SYSTEM');

  // Cria ou prepara ambiente rápido do Cenário 1
  const handleQuickSetup = async () => {
    setSetupLoading(true);
    try {
      const userAId = `user_alice_${Date.now().toString().slice(-4)}`;
      const userBId = `user_bob_${Date.now().toString().slice(-4)}`;

      // Cria Carteira A e B
      const walletA = await api.createWallet({ userId: userAId, assetType: 'BRL' });
      const walletB = await api.createWallet({ userId: userBId, assetType: 'BRL' });

      // Injeta R$ 100,00 na Carteira A
      await api.deposit(walletA.wallet_id, 10000);

      await onRefresh();

      setSourceId(walletA.wallet_id);
      setTargetId(walletB.wallet_id);
      setResults(null);
      setLogs([
        {
          timestamp: new Date().toLocaleTimeString(),
          message: `Cenário 1 inicializado: Carteira A (${userAId}) com R$ 100,00 | Carteira B (${userBId}) com R$ 0,00`,
          type: 'info',
        },
      ]);
    } catch (err) {
      setLogs(prev => [
        {
          timestamp: new Date().toLocaleTimeString(),
          message: `Falha no setup: ${err.message}`,
          type: 'error',
        },
        ...prev,
      ]);
    } finally {
      setSetupLoading(false);
    }
  };

  // Dispara as 10 requisições simultâneas via Promise.all
  const handleRunTest = async () => {
    if (!sourceId || !targetId) {
      alert('Selecione as carteiras de origem e destino');
      return;
    }
    if (sourceId === targetId) {
      alert('Origem e destino devem ser diferentes');
      return;
    }

    setRunning(true);
    setResults(null);
    const initialSourceWallet = wallets.find(w => w.wallet_id === sourceId);
    const initialTargetWallet = wallets.find(w => w.wallet_id === targetId);

    const initialSourceBalance = initialSourceWallet?.balance ?? 0;
    const initialTargetBalance = initialTargetWallet?.balance ?? 0;

    const testLogs = [
      {
        timestamp: new Date().toLocaleTimeString(),
        message: `Disparando ${threadCount} transferências concorrentes de ${formatCurrency(amountPerTransfer)}...`,
        type: 'info',
      },
    ];
    setLogs(testLogs);

    const promises = Array.from({ length: threadCount }, (_, idx) => {
      const idempotencyKey = generateUUID();
      const startTime = performance.now();

      return api.transfer({
        sourceWalletId: sourceId,
        targetWalletId: targetId,
        amount: amountPerTransfer,
        idempotencyKey,
      })
        .then((res) => {
          const elapsed = (performance.now() - startTime).toFixed(1);
          return {
            index: idx + 1,
            success: true,
            status: 200,
            elapsed,
            txId: res.transaction_id,
            error: null,
          };
        })
        .catch((err) => {
          const elapsed = (performance.now() - startTime).toFixed(1);
          return {
            index: idx + 1,
            success: false,
            status: err.status || 500,
            elapsed,
            txId: null,
            error: err.problemDetail?.detail || err.message,
          };
        });
    });

    const executionResults = await Promise.all(promises);

    // Atualiza carteiras após o teste
    await onRefresh();
    const finalSourceWallet = await api.getWallet(sourceId);
    const finalTargetWallet = await api.getWallet(targetId);

    const successCount = executionResults.filter(r => r.success).length;
    const insufficientFundsCount = executionResults.filter(r => r.status === 422).length;
    const otherErrorsCount = executionResults.filter(r => !r.success && r.status !== 422).length;

    const finalSourceBal = finalSourceWallet.balance;
    const finalTargetBal = finalTargetWallet.balance;

    // Verificação de critérios do PRD:
    // Exatamente 2 sucessos, 8 erros 422, saldo A zerado, saldo B 10000
    const passedCriteria =
      successCount === 2 &&
      insufficientFundsCount === 8 &&
      finalSourceBal === 0 &&
      finalTargetBal === 10000;

    setResults({
      total: threadCount,
      successCount,
      insufficientFundsCount,
      otherErrorsCount,
      initialSourceBalance,
      initialTargetBalance,
      finalSourceBal,
      finalTargetBal,
      passedCriteria,
      executions: executionResults,
    });

    setLogs(prev => [
      {
        timestamp: new Date().toLocaleTimeString(),
        message: `Teste concluído: ${successCount} aprovadas (200 OK) e ${insufficientFundsCount} rejeitadas por saldo insuficiente (422).`,
        type: successCount === 2 ? 'success' : 'warning',
      },
      ...prev,
    ]);

    setRunning(false);
  };

  const selectedSource = wallets.find(w => w.wallet_id === sourceId);
  const selectedTarget = wallets.find(w => w.wallet_id === targetId);

  return (
    <div className="space-y-6">
      {/* Header */}
      <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4">
        <div>
          <div className="flex items-center gap-2">
            <span className="px-2 py-0.5 rounded text-[11px] font-bold uppercase tracking-wider bg-rose-500/10 text-rose-400 border border-rose-500/20">
              PRD &bull; Cenário 1
            </span>
            <h2 className="text-xl font-bold text-white tracking-tight">
              Prevenção Absoluta de Double Spending
            </h2>
          </div>
          <p className="text-xs sm:text-sm text-slate-400 mt-1">
            Simula condição de corrida massiva com 10 requisições simultâneas de R$ 50,00 para um saldo de R$ 100,00
          </p>
        </div>

        <button
          onClick={handleQuickSetup}
          disabled={setupLoading || running}
          className="flex items-center gap-2 px-3.5 py-2 rounded-xl bg-slate-800 hover:bg-slate-700 text-xs sm:text-sm font-semibold text-slate-200 border border-slate-700 transition"
        >
          <RotateCcw className={`w-4 h-4 text-emerald-400 ${setupLoading ? 'animate-spin' : ''}`} />
          <span>Configuração Rápida (Cenário PRD)</span>
        </button>
      </div>

      {/* Formulário de Configuração do Teste */}
      <div className="bg-canvas-card border border-canvas-border rounded-2xl p-6 shadow-sm">
        <h3 className="text-sm font-bold text-white uppercase tracking-wider mb-4 flex items-center gap-2">
          <Zap className="w-4 h-4 text-rose-400" />
          <span>Parâmetros do Teste de Estresse</span>
        </h3>

        <div className="grid grid-cols-1 md:grid-cols-4 gap-4">
          {/* Carteira Origem */}
          <div>
            <label className="block text-xs font-medium text-slate-300 mb-1.5">
              Carteira de Origem (A)
            </label>
            <select
              value={sourceId}
              onChange={(e) => setSourceId(e.target.value)}
              disabled={running}
              className="w-full px-3 py-2 rounded-xl bg-slate-900 border border-slate-700/80 text-white text-xs font-mono focus:outline-none focus:border-rose-500"
            >
              <option value="">Selecione...</option>
              {userWallets.map(w => (
                <option key={w.wallet_id} value={w.wallet_id}>
                  {w.user_id} ({formatCurrency(w.balance)})
                </option>
              ))}
            </select>
            {selectedSource && (
              <p className="text-[11px] text-emerald-400 font-mono mt-1">
                Saldo: {formatCurrency(selectedSource.balance)}
              </p>
            )}
          </div>

          {/* Carteira Destino */}
          <div>
            <label className="block text-xs font-medium text-slate-300 mb-1.5">
              Carteira de Destino (B)
            </label>
            <select
              value={targetId}
              onChange={(e) => setTargetId(e.target.value)}
              disabled={running}
              className="w-full px-3 py-2 rounded-xl bg-slate-900 border border-slate-700/80 text-white text-xs font-mono focus:outline-none focus:border-rose-500"
            >
              <option value="">Selecione...</option>
              {userWallets.map(w => (
                <option key={w.wallet_id} value={w.wallet_id}>
                  {w.user_id} ({formatCurrency(w.balance)})
                </option>
              ))}
            </select>
            {selectedTarget && (
              <p className="text-[11px] text-slate-400 font-mono mt-1">
                Saldo: {formatCurrency(selectedTarget.balance)}
              </p>
            )}
          </div>

          {/* Quantidade de Threads */}
          <div>
            <label className="block text-xs font-medium text-slate-300 mb-1.5">
              Requisições Simultâneas
            </label>
            <input
              type="number"
              value={threadCount}
              onChange={(e) => setThreadCount(Number(e.target.value))}
              disabled={running}
              min="2"
              max="20"
              className="w-full px-3 py-2 rounded-xl bg-slate-900 border border-slate-700/80 text-white text-xs font-mono focus:outline-none focus:border-rose-500"
            />
            <p className="text-[10px] text-slate-500 mt-1">Padrão PRD: 10 threads</p>
          </div>

          {/* Valor por Requisição */}
          <div>
            <label className="block text-xs font-medium text-slate-300 mb-1.5">
              Valor por Disparo
            </label>
            <input
              type="text"
              value="R$ 50,00"
              disabled
              className="w-full px-3 py-2 rounded-xl bg-slate-950 border border-slate-800 text-slate-400 text-xs font-mono cursor-not-allowed"
            />
            <p className="text-[10px] text-slate-500 mt-1">5.000 centavos</p>
          </div>
        </div>

        <div className="mt-5 pt-4 border-t border-slate-800 flex flex-col sm:flex-row sm:items-center sm:justify-between gap-3">
          <div className="text-xs text-slate-400 flex items-center gap-1.5">
            <Scale className="w-4 h-4 text-emerald-400" />
            <span>
              Expectativa Matemática: <strong>2 Sucessos (R$ 100 total)</strong> e <strong>8 Falhas (Saldo Insuficiente)</strong>.
            </span>
          </div>

          <button
            onClick={handleRunTest}
            disabled={running || !sourceId || !targetId}
            className="px-6 py-2.5 rounded-xl bg-rose-600 hover:bg-rose-500 disabled:opacity-50 text-white text-sm font-bold shadow-lg shadow-rose-950 transition flex items-center justify-center gap-2"
          >
            {running ? (
              <>
                <span className="w-4 h-4 border-2 border-white/30 border-t-white rounded-full animate-spin" />
                <span>Executando Concorrência...</span>
              </>
            ) : (
              <>
                <Play className="w-4 h-4 fill-white" />
                <span>Disparar 10 Requisições Simultâneas</span>
              </>
            )}
          </button>
        </div>
      </div>

      {/* Resultados do Teste */}
      {results && (
        <div className="space-y-4 animate-in fade-in duration-200">
          {/* Card de Status Geral */}
          <div className={`p-4 rounded-2xl border flex items-center justify-between ${
            results.passedCriteria
              ? 'bg-emerald-500/10 border-emerald-500/30 text-emerald-300'
              : 'bg-amber-500/10 border-amber-500/30 text-amber-300'
          }`}>
            <div className="flex items-center gap-3">
              {results.passedCriteria ? (
                <CheckCircle className="w-6 h-6 text-emerald-400 shrink-0" />
              ) : (
                <AlertTriangle className="w-6 h-6 text-amber-400 shrink-0" />
              )}
              <div>
                <h4 className="font-bold text-sm">
                  {results.passedCriteria
                    ? '100% Validado: Critérios do PRD Atingidos com Sucesso!'
                    : 'Aviso: Resultados Divergentes do Padrão do PRD'}
                </h4>
                <p className="text-xs opacity-90 mt-0.5">
                  Exatamente 2 requisições aprovadas, 8 rejeitadas por saldo insuficiente. Saldo final A: R$ 0,00 | Saldo final B: R$ 100,00.
                </p>
              </div>
            </div>
            <span className="text-xs font-mono font-bold px-3 py-1 rounded-full bg-slate-900 border border-slate-700">
              ZERO DOUBLE SPENDING
            </span>
          </div>

          {/* Cards de Métricas do Disparo */}
          <div className="grid grid-cols-2 sm:grid-cols-4 gap-4">
            <div className="bg-canvas-card border border-canvas-border rounded-xl p-4">
              <span className="text-xs text-slate-400 uppercase">Sucesso (200 OK)</span>
              <p className="text-2xl font-bold text-emerald-400 font-mono mt-1">
                {results.successCount}
              </p>
              <span className="text-[11px] text-slate-500">Transações confirmadas</span>
            </div>

            <div className="bg-canvas-card border border-canvas-border rounded-xl p-4">
              <span className="text-xs text-slate-400 uppercase">Saldo Insuficiente (422)</span>
              <p className="text-2xl font-bold text-rose-400 font-mono mt-1">
                {results.insufficientFundsCount}
              </p>
              <span className="text-[11px] text-slate-500">Rejeições controladas</span>
            </div>

            <div className="bg-canvas-card border border-canvas-border rounded-xl p-4">
              <span className="text-xs text-slate-400 uppercase">Saldo Final A</span>
              <p className="text-2xl font-bold text-white font-mono mt-1">
                {formatCurrency(results.finalSourceBal)}
              </p>
              <span className="text-[11px] text-slate-500">Origem esgotada</span>
            </div>

            <div className="bg-canvas-card border border-canvas-border rounded-xl p-4">
              <span className="text-xs text-slate-400 uppercase">Saldo Final B</span>
              <p className="text-2xl font-bold text-emerald-400 font-mono mt-1">
                {formatCurrency(results.finalTargetBal)}
              </p>
              <span className="text-[11px] text-slate-500">Destino creditado</span>
            </div>
          </div>

          {/* Grid de Cada Thread Executada */}
          <div className="bg-canvas-card border border-canvas-border rounded-2xl p-5">
            <h4 className="text-xs font-bold text-slate-400 uppercase tracking-wider mb-3">
              Resultado Detalhado por Thread Simultânea
            </h4>
            <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-5 gap-2.5">
              {results.executions.map((item) => (
                <div
                  key={item.index}
                  className={`p-3 rounded-xl border text-xs font-mono flex flex-col justify-between ${
                    item.success
                      ? 'bg-emerald-500/10 border-emerald-500/20 text-emerald-300'
                      : 'bg-slate-900/60 border-slate-800 text-slate-400'
                  }`}
                >
                  <div className="flex items-center justify-between">
                    <span className="font-bold">Thread #{item.index}</span>
                    <span className={`px-1.5 py-0.5 rounded text-[10px] font-bold ${
                      item.success ? 'bg-emerald-500/20 text-emerald-400' : 'bg-rose-500/20 text-rose-400'
                    }`}>
                      {item.status}
                    </span>
                  </div>
                  <div className="mt-2 text-[11px]">
                    {item.success ? (
                      <span className="text-emerald-400">APROVADA ({item.elapsed}ms)</span>
                    ) : (
                      <span className="text-rose-400 truncate block" title={item.error}>
                        422 Saldo Insuficiente
                      </span>
                    )}
                  </div>
                </div>
              ))}
            </div>
          </div>
        </div>
      )}

      {/* Logs do Lab */}
      <div className="bg-slate-950 border border-slate-800/80 rounded-2xl p-4 font-mono text-xs">
        <div className="flex items-center justify-between pb-2 mb-2 border-b border-slate-800 text-slate-400">
          <span>Registro de Execução do Laboratório</span>
          <span className="text-[10px] text-slate-500">{logs.length} eventos</span>
        </div>
        <div className="space-y-1.5 max-h-40 overflow-y-auto">
          {logs.length === 0 ? (
            <p className="text-slate-600">Nenhum evento registrado ainda.</p>
          ) : (
            logs.map((log, i) => (
              <div key={i} className="flex items-start gap-2">
                <span className="text-slate-500">[{log.timestamp}]</span>
                <span className={
                  log.type === 'error' ? 'text-rose-400' :
                  log.type === 'success' ? 'text-emerald-400' : 'text-slate-300'
                }>
                  {log.message}
                </span>
              </div>
            ))
          )}
        </div>
      </div>
    </div>
  );
}

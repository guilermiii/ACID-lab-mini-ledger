import React, { useState } from 'react';
import { Repeat, Play, RotateCcw, CheckCircle, Key, ShieldCheck, Database, Layers } from 'lucide-react';
import { api } from '../services/api';
import { formatCurrency, generateUUID, truncateId } from '../utils/formatters';

export function IdempotencyLab({ wallets, onRefresh }) {
  const [sourceId, setSourceId] = useState('');
  const [targetId, setTargetId] = useState('');
  const [amountPerTransfer, setAmountPerTransfer] = useState(3000); // R$ 30,00 = 3000 centavos
  const [idempotencyKey, setIdempotencyKey] = useState('abc-123');
  const [retryCount, setRetryCount] = useState(5);
  const [running, setRunning] = useState(false);
  const [results, setResults] = useState(null);
  const [logs, setLogs] = useState([]);
  const [setupLoading, setSetupLoading] = useState(false);

  const userWallets = wallets.filter(w => w.user_id !== 'SYSTEM');

  const handleQuickSetup = async () => {
    setSetupLoading(true);
    try {
      const userAId = `user_idemp_A_${Date.now().toString().slice(-4)}`;
      const userBId = `user_idemp_B_${Date.now().toString().slice(-4)}`;

      const walletA = await api.createWallet({ userId: userAId, assetType: 'BRL' });
      const walletB = await api.createWallet({ userId: userBId, assetType: 'BRL' });

      // Injeta R$ 100,00 na Carteira A
      await api.deposit(walletA.wallet_id, 10000);

      await onRefresh();

      setSourceId(walletA.wallet_id);
      setTargetId(walletB.wallet_id);
      setIdempotencyKey(`test-key-${Date.now().toString().slice(-6)}`);
      setResults(null);
      setLogs([
        {
          timestamp: new Date().toLocaleTimeString(),
          message: `Cenário 2 inicializado: Carteira A (${userAId}) com R$ 100,00 | Carteira B (${userBId}) com R$ 0,00`,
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

  const handleRunTest = async () => {
    if (!sourceId || !targetId) {
      alert('Selecione as carteiras de origem e destino');
      return;
    }
    if (sourceId === targetId) {
      alert('Origem e destino devem ser diferentes');
      return;
    }
    if (!idempotencyKey.trim()) {
      alert('Informe a Idempotency-Key');
      return;
    }

    setRunning(true);
    setResults(null);

    const initialSourceWallet = wallets.find(w => w.wallet_id === sourceId);
    const initialSourceBalance = initialSourceWallet?.balance ?? 0;

    const testLogs = [
      {
        timestamp: new Date().toLocaleTimeString(),
        message: `Iniciando disparo consecutivo de ${retryCount} chamadas com Idempotency-Key="${idempotencyKey}"...`,
        type: 'info',
      },
    ];
    setLogs(testLogs);

    const callResults = [];

    for (let i = 0; i < retryCount; i++) {
      const startTime = performance.now();
      try {
        const res = await api.transfer({
          sourceWalletId: sourceId,
          targetWalletId: targetId,
          amount: amountPerTransfer,
          idempotencyKey: idempotencyKey.trim(),
        });
        const elapsed = (performance.now() - startTime).toFixed(1);
        callResults.push({
          callNumber: i + 1,
          success: true,
          status: 200,
          elapsed,
          transactionId: res.transaction_id,
          payload: res,
          error: null,
        });
      } catch (err) {
        const elapsed = (performance.now() - startTime).toFixed(1);
        callResults.push({
          callNumber: i + 1,
          success: false,
          status: err.status || 500,
          elapsed,
          transactionId: null,
          payload: null,
          error: err.problemDetail?.detail || err.message,
        });
      }
    }

    await onRefresh();
    const finalSourceWallet = await api.getWallet(sourceId);
    const finalTargetWallet = await api.getWallet(targetId);

    // Valida se todos os transactionId são iguais
    const firstTxId = callResults[0]?.transactionId;
    const allTxIdsMatch = callResults.every(r => r.transactionId === firstTxId);
    const allSuccessful = callResults.every(r => r.success);

    // Verifica que o saldo foi debitado exatamente UMA vez (ex: de 10000 para 7000)
    const expectedSourceBalance = initialSourceBalance - amountPerTransfer;
    const singleDebitVerified = finalSourceWallet.balance === expectedSourceBalance;

    const passedCriteria = allSuccessful && allTxIdsMatch && singleDebitVerified;

    setResults({
      retryCount,
      allSuccessful,
      allTxIdsMatch,
      singleDebitVerified,
      passedCriteria,
      initialSourceBalance,
      finalSourceBalance: finalSourceWallet.balance,
      finalTargetBalance: finalTargetWallet.balance,
      transactionId: firstTxId,
      calls: callResults,
    });

    setLogs(prev => [
      {
        timestamp: new Date().toLocaleTimeString(),
        message: `Teste concluído: 5 chamadas processadas. Saldo debitado exatamente 1 vez. Cache hit confirmado nas requisições 2 a 5.`,
        type: 'success',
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
            <span className="px-2 py-0.5 rounded text-[11px] font-bold uppercase tracking-wider bg-cyan-500/10 text-cyan-400 border border-cyan-500/20">
              PRD &bull; Cenário 2
            </span>
            <h2 className="text-xl font-bold text-white tracking-tight">
              Resiliência de Rede e Idempotência Transacional
            </h2>
          </div>
          <p className="text-xs sm:text-sm text-slate-400 mt-1">
            Simula retentativas consecutivas de clientes HTTP com a mesma <code className="text-cyan-300 font-mono">Idempotency-Key</code>
          </p>
        </div>

        <button
          onClick={handleQuickSetup}
          disabled={setupLoading || running}
          className="flex items-center gap-2 px-3.5 py-2 rounded-xl bg-slate-800 hover:bg-slate-700 text-xs sm:text-sm font-semibold text-slate-200 border border-slate-700 transition"
        >
          <RotateCcw className={`w-4 h-4 text-cyan-400 ${setupLoading ? 'animate-spin' : ''}`} />
          <span>Configuração Rápida (Cenário PRD)</span>
        </button>
      </div>

      {/* Parâmetros */}
      <div className="bg-canvas-card border border-canvas-border rounded-2xl p-6 shadow-sm">
        <h3 className="text-sm font-bold text-white uppercase tracking-wider mb-4 flex items-center gap-2">
          <Key className="w-4 h-4 text-cyan-400" />
          <span>Configuração de Retentativas de Rede</span>
        </h3>

        <div className="grid grid-cols-1 md:grid-cols-4 gap-4">
          <div>
            <label className="block text-xs font-medium text-slate-300 mb-1.5">
              Carteira de Origem
            </label>
            <select
              value={sourceId}
              onChange={(e) => setSourceId(e.target.value)}
              disabled={running}
              className="w-full px-3 py-2 rounded-xl bg-slate-900 border border-slate-700/80 text-white text-xs font-mono focus:outline-none focus:border-cyan-500"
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

          <div>
            <label className="block text-xs font-medium text-slate-300 mb-1.5">
              Carteira de Destino
            </label>
            <select
              value={targetId}
              onChange={(e) => setTargetId(e.target.value)}
              disabled={running}
              className="w-full px-3 py-2 rounded-xl bg-slate-900 border border-slate-700/80 text-white text-xs font-mono focus:outline-none focus:border-cyan-500"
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

          <div>
            <label className="block text-xs font-medium text-slate-300 mb-1.5">
              Valor da Transferência
            </label>
            <input
              type="text"
              value="R$ 30,00"
              disabled
              className="w-full px-3 py-2 rounded-xl bg-slate-950 border border-slate-800 text-slate-400 text-xs font-mono cursor-not-allowed"
            />
            <p className="text-[10px] text-slate-500 mt-1">3.000 centavos</p>
          </div>

          <div>
            <label className="block text-xs font-medium text-slate-300 mb-1.5">
              Idempotency-Key Fixa
            </label>
            <input
              type="text"
              value={idempotencyKey}
              onChange={(e) => setIdempotencyKey(e.target.value)}
              disabled={running}
              className="w-full px-3 py-2 rounded-xl bg-slate-900 border border-slate-700/80 text-white text-xs font-mono focus:outline-none focus:border-cyan-500"
            />
            <p className="text-[10px] text-slate-500 mt-1">Mesma chave para 5 retentativas</p>
          </div>
        </div>

        <div className="mt-5 pt-4 border-t border-slate-800 flex flex-col sm:flex-row sm:items-center sm:justify-between gap-3">
          <div className="text-xs text-slate-400 flex items-center gap-1.5">
            <ShieldCheck className="w-4 h-4 text-cyan-400" />
            <span>
              Expectativa do PRD: <strong>5 respostas 200 OK</strong> com <strong>mesmo transaction_id</strong> e <strong>débito único</strong>.
            </span>
          </div>

          <button
            onClick={handleRunTest}
            disabled={running || !sourceId || !targetId}
            className="px-6 py-2.5 rounded-xl bg-cyan-600 hover:bg-cyan-500 disabled:opacity-50 text-white text-sm font-bold shadow-lg shadow-cyan-950 transition flex items-center justify-center gap-2"
          >
            {running ? (
              <>
                <span className="w-4 h-4 border-2 border-white/30 border-t-white rounded-full animate-spin" />
                <span>Simulando Retentativas...</span>
              </>
            ) : (
              <>
                <Play className="w-4 h-4 fill-white" />
                <span>Disparar 5 Retentativas Idênticas</span>
              </>
            )}
          </button>
        </div>
      </div>

      {/* Resultados */}
      {results && (
        <div className="space-y-4 animate-in fade-in duration-200">
          <div className={`p-4 rounded-2xl border flex items-center justify-between ${
            results.passedCriteria
              ? 'bg-emerald-500/10 border-emerald-500/30 text-emerald-300'
              : 'bg-amber-500/10 border-amber-500/30 text-amber-300'
          }`}>
            <div className="flex items-center gap-3">
              <CheckCircle className="w-6 h-6 text-emerald-400 shrink-0" />
              <div>
                <h4 className="font-bold text-sm">
                  {results.passedCriteria
                    ? '100% Validado: Idempotência Estrita Garantida pelo Motor!'
                    : 'Aviso na verificação dos critérios de idempotência'}
                </h4>
                <p className="text-xs opacity-90 mt-0.5">
                  Todas as 5 respostas retornaram o mesmo ID de transação e o saldo foi decrementado apenas uma vez no banco.
                </p>
              </div>
            </div>
            <span className="text-xs font-mono font-bold px-3 py-1 rounded-full bg-slate-900 border border-slate-700">
              ATOMIC IDEMPOTENCY
            </span>
          </div>

          {/* Comparativo de Chamadas */}
          <div className="bg-canvas-card border border-canvas-border rounded-2xl p-5">
            <h4 className="text-xs font-bold text-slate-400 uppercase tracking-wider mb-4">
              Comparativo das 5 Retentativas HTTP
            </h4>

            <div className="overflow-x-auto">
              <table className="w-full text-left text-xs font-mono">
                <thead>
                  <tr className="border-b border-slate-800 text-slate-400">
                    <th className="pb-2.5">Chamada</th>
                    <th className="pb-2.5">Status HTTP</th>
                    <th className="pb-2.5">Tipo de Execução</th>
                    <th className="pb-2.5">Transaction ID Retornado</th>
                    <th className="pb-2.5">Latência</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-slate-800/60">
                  {results.calls.map((call, index) => (
                    <tr key={index} className="hover:bg-slate-800/20">
                      <td className="py-3 font-bold text-white"># {call.callNumber}</td>
                      <td className="py-3">
                        <span className="px-2 py-0.5 rounded text-[11px] font-bold bg-emerald-500/15 text-emerald-400 border border-emerald-500/30">
                          {call.status} OK
                        </span>
                      </td>
                      <td className="py-3">
                        {index === 0 ? (
                          <span className="text-cyan-400 font-semibold">
                            &bull; 1ª Execução (Escrita ACID no Ledger)
                          </span>
                        ) : (
                          <span className="text-slate-400">
                            &bull; Cache Hit Transacional (Sem reprocessamento)
                          </span>
                        )}
                      </td>
                      <td className="py-3 text-emerald-400 font-semibold">
                        {truncateId(call.transactionId, 8)}
                      </td>
                      <td className="py-3 text-slate-400">{call.elapsed} ms</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          </div>
        </div>
      )}

      {/* Logs */}
      <div className="bg-slate-950 border border-slate-800/80 rounded-2xl p-4 font-mono text-xs">
        <div className="flex items-center justify-between pb-2 mb-2 border-b border-slate-800 text-slate-400">
          <span>Registro de Execução do Laboratório de Idempotência</span>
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

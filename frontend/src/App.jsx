import React, { useState, useEffect, useCallback } from 'react';
import { Navbar } from './components/Navbar';
import { MetricCards } from './components/MetricCards';
import { WalletList } from './components/WalletList';
import { CreateWalletModal } from './components/CreateWalletModal';
import { DepositModal } from './components/DepositModal';
import { TransferModal } from './components/TransferModal';
import { StatementModal } from './components/StatementModal';
import { DoubleSpendingLab } from './components/DoubleSpendingLab';
import { IdempotencyLab } from './components/IdempotencyLab';
import { api } from './services/api';
import { AlertTriangle, Github } from 'lucide-react';

export default function App() {
  const [activeTab, setActiveTab] = useState('wallets');
  const [wallets, setWallets] = useState([]);
  const [health, setHealth] = useState(null);
  const [loading, setLoading] = useState(false);
  const [connectionError, setConnectionError] = useState(null);

  // Modais
  const [createOpen, setCreateOpen] = useState(false);
  const [depositState, setDepositState] = useState({ isOpen: false, wallet: null });
  const [transferState, setTransferState] = useState({ isOpen: false, source: null, target: null });
  const [statementState, setStatementState] = useState({ isOpen: false, wallet: null });

  const loadData = useCallback(async () => {
    setLoading(true);
    setConnectionError(null);
    try {
      const [walletsData, healthData] = await Promise.all([
        api.getWallets().catch((e) => {
          setConnectionError(e.message || 'Falha ao conectar com o backend');
          return [];
        }),
        api.getHealth().catch(() => ({ status: 'DOWN' })),
      ]);
      setWallets(walletsData || []);
      setHealth(healthData);
    } catch (err) {
      setConnectionError(err.message || 'Erro inesperado');
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    loadData();
    // Polling a cada 30 segundos
    const interval = setInterval(loadData, 30000);
    return () => clearInterval(interval);
  }, [loadData]);

  return (
    <div className="min-h-screen flex flex-col bg-[#080c14] text-slate-100">
      <Navbar
        activeTab={activeTab}
        setActiveTab={setActiveTab}
        health={health}
        onRefresh={loadData}
        loading={loading}
      />

      <main className="flex-1 max-w-7xl w-full mx-auto px-4 sm:px-6 lg:px-8 py-8">
        {connectionError && (
          <div className="mb-6 p-4 rounded-2xl bg-rose-500/10 border border-rose-500/20 text-rose-300 text-xs flex items-center justify-between">
            <div className="flex items-center gap-2">
              <AlertTriangle className="w-4 h-4 text-rose-400 shrink-0" />
              <span>
                <strong>Aviso de Conexão:</strong> Não foi possível sincronizar com o backend em <code>http://localhost:8080</code>. Verifique se o container está em execução.
              </span>
            </div>
            <button
              onClick={loadData}
              className="px-3 py-1 rounded-lg bg-rose-500/20 hover:bg-rose-500/30 font-semibold transition"
            >
              Tentar Novamente
            </button>
          </div>
        )}

        {/* Indicadores de Métricas Globais */}
        <MetricCards wallets={wallets} />

        {/* Visualização de Abas */}
        {activeTab === 'wallets' && (
          <WalletList
            wallets={wallets}
            onOpenCreate={() => setCreateOpen(true)}
            onOpenDeposit={(w) => setDepositState({ isOpen: true, wallet: w })}
            onOpenTransfer={(src, tgt) => setTransferState({ isOpen: true, source: src, target: tgt })}
            onOpenStatement={(w) => setStatementState({ isOpen: true, wallet: w })}
          />
        )}

        {activeTab === 'double-spending' && (
          <DoubleSpendingLab wallets={wallets} onRefresh={loadData} />
        )}

        {activeTab === 'idempotency' && (
          <IdempotencyLab wallets={wallets} onRefresh={loadData} />
        )}
      </main>

      {/* Modais Globais */}
      <CreateWalletModal
        isOpen={createOpen}
        onClose={() => setCreateOpen(false)}
        onSuccess={loadData}
      />

      <DepositModal
        isOpen={depositState.isOpen}
        wallet={depositState.wallet}
        initialWallet={depositState.wallet}
        wallets={wallets}
        onClose={() => setDepositState({ isOpen: false, wallet: null })}
        onSuccess={loadData}
      />

      <TransferModal
        isOpen={transferState.isOpen}
        initialSource={transferState.source}
        initialTarget={transferState.target}
        wallets={wallets}
        onClose={() => setTransferState({ isOpen: false, source: null, target: null })}
        onSuccess={loadData}
      />

      <StatementModal
        isOpen={statementState.isOpen}
        wallet={statementState.wallet}
        onClose={() => setStatementState({ isOpen: false, wallet: null })}
      />

      {/* Footer */}
      <footer className="border-t border-canvas-border py-6 bg-canvas-900/40 text-xs text-slate-500">
        <div className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 flex flex-col sm:flex-row items-center justify-between gap-4">
          <p>
            Mini Ledger &bull; Core Banking Transaction Engine com Partidas Dobradas &bull; Java 25 & React 18
          </p>
          <div className="flex items-center gap-4">
            <a
              href="http://localhost:8080/swagger-ui.html"
              target="_blank"
              rel="noreferrer"
              className="hover:text-slate-300 transition"
            >
              Documentação OpenAPI
            </a>
            <span className="text-slate-700">&bull;</span>
            <a
              href="http://localhost:8080/actuator/prometheus"
              target="_blank"
              rel="noreferrer"
              className="hover:text-slate-300 transition"
            >
              Métricas Prometheus
            </a>
          </div>
        </div>
      </footer>
    </div>
  );
}

const BASE_URL = import.meta.env.VITE_API_BASE || '';

async function request(path, options = {}) {
  const url = `${BASE_URL}${path}`;
  const headers = {
    'Content-Type': 'application/json',
    ...(options.headers || {}),
  };

  const response = await fetch(url, {
    ...options,
    headers,
  });

  const contentType = response.headers.get('content-type') || '';
  let data = null;
  if (contentType.includes('json')) {
    data = await response.json();
  } else {
    data = await response.text();
  }

  if (!response.ok) {
    const error = new Error(data?.detail || data?.title || response.statusText || 'Erro na requisição');
    error.status = response.status;
    error.problemDetail = data;
    throw error;
  }

  return data;
}

export const api = {
  // Carteiras
  getWallets: async () => {
    return request('/api/v1/wallets');
  },

  getWallet: async (id) => {
    return request(`/api/v1/wallets/${id}`);
  },

  createWallet: async ({ userId, assetType = 'BRL' }) => {
    return request('/api/v1/wallets', {
      method: 'POST',
      body: JSON.stringify({ user_id: userId, asset_type: assetType }),
    });
  },

  // Aporte primário (Cash-in)
  deposit: async (walletId, amount) => {
    return request(`/api/v1/wallets/${walletId}/deposits`, {
      method: 'POST',
      body: JSON.stringify({ amount: Number(amount) }),
    });
  },

  // Transferência P2P atômica
  transfer: async ({ sourceWalletId, targetWalletId, amount, idempotencyKey }) => {
    return request('/api/v1/transfers', {
      method: 'POST',
      headers: {
        'Idempotency-Key': idempotencyKey,
      },
      body: JSON.stringify({
        source_wallet_id: sourceWalletId,
        target_wallet_id: targetWalletId,
        amount: Number(amount),
      }),
    });
  },

  // Extrato consolidado
  getStatement: async (walletId, page = 0, limit = 20) => {
    return request(`/api/v1/wallets/${walletId}/statement?page=${page}&limit=${limit}`);
  },

  // Saúde do sistema
  getHealth: async () => {
    return request('/actuator/health');
  },
};

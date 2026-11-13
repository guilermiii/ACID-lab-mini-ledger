/**
 * Formata centavos inteiros (long) para formato de moeda brasileiro (BRL)
 * Exemplo: 10000 -> "R$ 100,00"
 */
export function formatCurrency(cents, assetType = 'BRL') {
  if (cents === null || cents === undefined || isNaN(cents)) {
    return 'R$ 0,00';
  }
  const numericValue = Number(cents) / 100;
  return new Intl.NumberFormat('pt-BR', {
    style: 'currency',
    currency: assetType === 'BRL' ? 'BRL' : 'USD',
  }).format(numericValue);
}

/**
 * Converte string ou float em reais para centavos inteiros (long)
 * Exemplo: "100,50" -> 10050
 */
export function parseCurrencyToCents(value) {
  if (!value) return 0;
  if (typeof value === 'number') return Math.round(value * 100);
  
  // Limpa caracteres não numéricos exceto vírgula e ponto
  const clean = value.toString().replace(/[^\d.,]/g, '').replace(',', '.');
  const parsed = parseFloat(clean);
  if (isNaN(parsed)) return 0;
  return Math.round(parsed * 100);
}

/**
 * Formata data ISO para padrão brasileiro legível
 */
export function formatDate(isoString) {
  if (!isoString) return '-';
  try {
    const d = new Date(isoString);
    return new Intl.DateTimeFormat('pt-BR', {
      day: '2-digit',
      month: '2-digit',
      year: 'numeric',
      hour: '2-digit',
      minute: '2-digit',
      second: '2-digit',
    }).format(d);
  } catch {
    return isoString;
  }
}

/**
 * Encurta UUID para exibição compacta
 */
export function truncateId(uuid, len = 6) {
  if (!uuid) return '-';
  if (uuid === '00000000-0000-0000-0000-000000000000') return 'SYSTEM_RESERVE';
  if (uuid.length <= len * 2 + 3) return uuid;
  return `${uuid.substring(0, len)}...${uuid.substring(uuid.length - len)}`;
}

/**
 * Gera UUID v4
 */
export function generateUUID() {
  if (typeof crypto !== 'undefined' && crypto.randomUUID) {
    return crypto.randomUUID();
  }
  return 'xxxxxxxx-xxxx-4xxx-yxxx-xxxxxxxxxxxx'.replace(/[xy]/g, function (c) {
    const r = (Math.random() * 16) | 0;
    const v = c === 'x' ? r : (r & 0x3) | 0x8;
    return v.toString(16);
  });
}

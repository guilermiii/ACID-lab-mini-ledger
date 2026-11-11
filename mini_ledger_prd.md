# Product Requirements Document (PRD) — Mini Ledger & Carteira Digital

---

## 1. Visão Geral e Proposta de Valor

### 1.1 Objetivo do Produto
Construir um motor transacional financeiro (*core banking ledger*) resiliente, focado em consistência estrita de dados, imutabilidade contábil e prevenção absoluta de *double spending* em cenários de concorrência massiva.

### 1.2 O Problema
Sistemas financeiros distribuídos enfrentam falhas de rede intermitentes e picos de requisições simultâneas. Sistemas construídos sem o devido tratamento de concorrência sofrem de condições de corrida (*race conditions*), permitindo que um usuário gaste saldo que já não possui, ou gerando cobranças duplicadas devido a retentativas de clientes HTTP.

---

## 2. Fronteiras do Escopo (MVP)

| Dentro do Escopo (In Scope) | Fora do Escopo (Out of Scope) |
|---|---|
| Abertura e consulta de contas/carteiras | Autenticação complexa (OAuth2, MFA, biometria) |
| Depósito inicial via conta técnica do sistema | Integração real com arranjos de pagamento (PIX, TED, Cartão) |
| Transferências P2P atômicas com partidas dobradas | Suporte a múltiplas moedas (câmbio / FX) |
| Tratamento de idempotência no cabeçalho HTTP | Juros, cheque especial ou linhas de crédito |
| Extrato com paginação determinística | Interface gráfica (UI web/mobile) |

---

## 3. Modelo Contábil e Regras de Negócio Fundamentais

### 3.1 Contabilidade por Partidas Dobradas (*Double-Entry Bookkeeping*)
* Nenhuma quantia é criada ou destruída sem contrapartida.
* Toda transação é composta por pelo menos **dois lançamentos vinculados**:
  * **Débito:** decremento na conta de origem.
  * **Crédito:** incremento na conta de destino.
* A soma algébrica de todos os lançamentos em uma transação deve ser **rigorosamente zero**:
  $$\sum \text{Lançamentos} = 0$$
* A tabela de lançamentos (*ledger entries*) é **estritamente append-only**: registros nunca são alterados (`UPDATE`) ou deletados (`DELETE`).

### 3.2 Representação Monetária
* **Ponto flutuante é expressamente proibido** (`float`, `double`).
* Todos os valores monetários são manipulados e persistidos como **inteiros da menor fração monetária** (`bigint` em centavos). Exemplo: `R$ 10,50` $\rightarrow$ `1050`.

### 3.3 Regras de Saldo
* O saldo operacional de uma carteira de usuário **nunca pode ser menor que zero**.
* Contas técnicas do sistema (`SYSTEM_RESERVE`) podem operar com saldo negativo para representar emissão/aporte primário de liquidez.

---

## 4. Requisitos Funcionais

### RF01: Abertura de Carteira
* **Descrição:** Cria uma carteira associada a um `user_id`.
* **Regra:** Um usuário pode ter apenas uma carteira ativa por tipo de ativo.
* **Payload de Saída:** Identificador (`wallet_id`), status (`ACTIVE`), saldo atual (`0`) e timestamp de criação.

### RF02: Aporte de Saldo (Depósito Primário)
* **Descrição:** Injeta capital inicial na carteira para fins de teste e simulação de cash-in.
* **Mecanismo:** Débito na conta `SYSTEM_RESERVE` e crédito na conta do usuário.

### RF03: Transferência P2P com Idempotência
* **Descrição:** Move fundos entre duas carteiras de usuários distintos.
* **Controle de Idempotência:**
  * O cliente envia obrigatoriamente o cabeçalho `Idempotency-Key: <UUIDv4>`.
  * Se a chave já tiver sido processada com sucesso, o sistema retorna o payload armazenado com status `200 OK`, sem reprocessar a transferência.
  * Se a chave estiver sendo processada concorrentemente, o sistema retorna `409 Conflict`.
* **Fluxo de Validação:**
  1. A carteira de origem difere da carteira de destino.
  2. O valor da transferência é estritamente maior que zero (`amount > 0`).
  3. A carteira de origem possui saldo suficiente no momento exato da execução.

### RF04: Consulta de Extrato e Saldo Consolidado
* **Descrição:** Retorna o histórico cronológico de lançamentos contábeis de uma carteira.
* **Requisitos:**
  * Paginação via cursor ou offset/limit (`limit=20`, `page=1`).
  * Cada item detalha: `entry_id`, `transaction_id`, `type` (`DEBIT` ou `CREDIT`), `amount`, `counterpart_wallet_id` e `created_at`.
  * O saldo consolidado retornado deve coincidir com o somatório de todos os lançamentos históricos associados à conta.

---

## 5. Requisitos Não Funcionais & Decisões Arquiteturais

### RNF01: Isolamento Transacional e Prevenção de Deadlocks
* Transações executadas com transações ACID (`Read Committed` com bloqueio pessimista explícito ou isolamento `Serializable`).
* **Prevenção de Deadlock:** Ao bloquear duas contas simultaneamente para uma transferência (via `SELECT ... FOR UPDATE`), o sistema deve ordenar a aquisição de travas de forma determinística pelo identificador (`ORDER BY wallet_id ASC`).

```
Exemplo de Concorrência P2P:
Thread A: Transfere da Conta 1 para a Conta 2
Thread B: Transfere da Conta 2 para a Conta 1

Ordem de travamento unificada:
Ambas as threads bloqueiam obrigatoriamente a Conta 1 primeiro, 
depois a Conta 2. Deadlock eliminado a nível de desenho.
```

### RNF02: Mecanismo de Idempotência
* Armazenamento em tabela dedicada no banco de dados relacional para persistência transacional atômica:
  * Campos: `key` (PK), `request_hash`, `response_body`, `status_code`, `created_at`.
* O registro da chave de idempotência e os lançamentos contábeis são confirmados no mesmo `COMMIT`.

### RNF03: Observabilidade e Auditoria
* Logs estruturados em formato JSON com identificadores de rastreamento (`trace_id`, `request_id`).
* Métricas expostas: taxa de conflitos de concorrência (`409`), falhas de saldo insuficiente (`422`) e latência média das transações.

### RNF04: Stack
* backend em java 25 com springboot utilizando mavem e aplication properties com estrutura yaml e banco de dados postgres, utilizar migrations com flyway,
---

## 6. Critérios de Aceite e Cenários de Stress (O Diferencial de Portfólio)

### Cenário 1: Condição de Corrida (Double Spending Test)
* **Condição Inicial:** Carteira A possui saldo de `R$ 100,00` (10.000 centavos). Carteira B possui saldo `R$ 0,00`.
* **Ação:** Disparo simultâneo (paralelo via script de carga/stress) de **10 requisições HTTP** solicitando transferência de `R$ 50,00` da Carteira A para a Carteira B.
* **Critério de Sucesso:**
  * Exatamente **2 requisições** retornam sucesso (`200 OK` ou `201 Created`).
  * **8 requisições** retornam erro controlado de negócio (`422 Unprocessable Entity - Saldo Insuficiente`).
  * Saldo final da Carteira A: `R$ 0,00`.
  * Saldo final da Carteira B: `R$ 100,00`.
  * Soma total das transações no Ledger permanece rigorosamente `0`.

### Cenário 2: Resiliência de Rede e Idempotência
* **Condição Inicial:** Envio de uma transferência de `R$ 30,00` com `Idempotency-Key: abc-123`.
* **Ação:** O cliente envia 5 chamadas idênticas consecutivas com a mesma chave.
* **Critério de Sucesso:**
  * Apenas um débito e um crédito são registrados no banco.
  * Todas as 5 respostas retornam o mesmo `transaction_id` e payload idêntico.
  * O saldo é decrementado apenas uma vez.

---

## 7. Estrutura de Endpoints da API

```http
POST   /api/v1/wallets                   # Cria nova carteira
GET    /api/v1/wallets/{id}              # Consulta saldo e status
POST   /api/v1/wallets/{id}/deposits     # Injeta saldo (Cash-in)
POST   /api/v1/transfers                 # Executa transferência P2P [Headers: Idempotency-Key]
GET    /api/v1/wallets/{id}/statement    # Consulta extrato paginado
```

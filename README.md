<div align="center">

![Mini Ledger Architecture](assets/architecture.svg)

# 💳 Mini Ledger — Core Banking Transaction Engine

**Motor transacional bancário de alta resiliência focado em partidas dobradas, prevenção absoluta de *double spending* e consistência estrita de dados sob concorrência massiva.**

[![Java 25](https://img.shields.io/badge/Java-25-ED8B00?style=for-the-badge&logo=openjdk&logoColor=white)](https://openjdk.org/)
[![Spring Boot 4.1](https://img.shields.io/badge/Spring%20Boot-4.1.2-6DB33F?style=for-the-badge&logo=springboot&logoColor=white)](https://spring.io/projects/spring-boot)
[![React 18](https://img.shields.io/badge/React-18-61DAFB?style=for-the-badge&logo=react&logoColor=black)](https://react.dev/)
[![Tailwind CSS](https://img.shields.io/badge/Tailwind_CSS-3.4-38B2AC?style=for-the-badge&logo=tailwind-css&logoColor=white)](https://tailwindcss.com/)
[![PostgreSQL 16](https://img.shields.io/badge/PostgreSQL-16-4169E1?style=for-the-badge&logo=postgresql&logoColor=white)](https://www.postgresql.org/)
[![Docker Compose](https://img.shields.io/badge/Docker-Compose-2496ED?style=for-the-badge&logo=docker&logoColor=white)](https://www.docker.com/)
[![Tests Passing](https://img.shields.io/badge/Tests-30%2F30%20Passing-00f59b?style=for-the-badge&logo=junit5&logoColor=white)]()
[![OpenAPI 3](https://img.shields.io/badge/Swagger-OpenAPI%203-85EA2D?style=for-the-badge&logo=swagger&logoColor=black)](http://localhost:8080/swagger-ui.html)
[![License: Apache 2.0](https://img.shields.io/badge/License-Apache%202.0-blue?style=for-the-badge)](LICENSE)

</div>

---

## 📌 Visão Geral e Proposta de Valor

Em sistemas financeiros distribuídos, falhas de rede intermitentes e picos de requisições simultâneas expõem aplicações a **condições de corrida (*race conditions*)** e **duplicação de transações**. Sem o devido tratamento no nível arquitetural e no banco de dados, clientes podem gastar saldos que não possuem (*double spending*) ou serem cobrados múltiplas vezes por retentativas HTTP.

O **Mini Ledger** foi desenhado para solucionar esses desafios no cerne do motor contábil, combinando:
1. **Contabilidade por Partidas Dobradas (*Double-Entry Bookkeeping*):** Cada transação possui débitos e créditos vinculados cuja soma algébrica é rigorosamente zero ($\sum \text{Lançamentos} = 0$).
2. **Imutabilidade Contábil (*Append-Only*):** A tabela de lançamentos contábeis (`ledger_entries`) nunca sofre `UPDATE` ou `DELETE`. Correções são feitas exclusivamente por estornos ou novos lançamentos.
3. **Prevenção Determinística de Deadlocks:** Ordenação ascendente obrigatória dos identificadores de conta na aquisição de travas pessimistas (`ORDER BY wallet_id ASC`).
4. **Idempotência Transacional no Banco de Dados:** Persistência atômica da chave `Idempotency-Key` e da resposta na mesma transação contábil (`COMMIT` único).
5. **Acurácia Monetária Estrita:** Manipulação e persistência de moeda em centavos inteiros (`BIGINT` / `long`), eliminando riscos de arredondamento de ponto flutuante.

---

## 🏗️ Arquitetura e Decisões de Engenharia

O projeto adota uma arquitetura em camadas limpa, desacoplada e de fácil manutenção, ideal tanto para sistemas corporativos quanto para portfólio de engenharia de software de alto impacto:

```mermaid
flowchart TD
    subgraph Client_Layer ["Clientes, UI & Orquestração"]
        WEB["Frontend React + Tailwind (Porta :3001)"]
        HTTP["Cliente HTTP / App / Gateway"]
        K8S["Kubernetes (Liveness & Readiness Probes)"]
        PROM["Prometheus Server (/actuator/prometheus)"]
    end

    subgraph Controller_Layer ["Camada REST Controller & DTOs (Porta :8080)"]
        WC["WalletController (/api/v1/wallets)"]
        TC["TransferController (/api/v1/transfers)"]
        SW["Swagger UI (/swagger-ui.html)"]
        GEH["GlobalExceptionHandler (RFC 7807 ProblemDetail)"]
    end

    subgraph Service_Layer ["Camada Service & Regras de Negócio"]
        WS["WalletService"]
        DS["DepositService (Cash-in via SYSTEM_RESERVE)"]
        TS["TransferService (Lock Determinístico + Idempotência)"]
        SS["StatementService (Extrato e Conciliação)"]
    end

    subgraph Persistence_Layer ["Camada de Persistência (PostgreSQL 16)"]
        WR[("wallets (PESSIMISTIC_WRITE)")]
        TR[("transactions")]
        LER[("ledger_entries (Append-Only)")]
        IR[("idempotency_keys")]
    end

    WEB -->|Reverse Proxy /api/| WC
    WEB -->|Reverse Proxy /api/| TC
    HTTP -->|Requests JSON| WC
    HTTP -->|Header: Idempotency-Key| TC
    K8S -->|Sondas de Saúde| WC
    PROM -->|Scrape de Métricas| WC
    
    WC --> WS
    WC --> DS
    WC --> SS
    TC --> TS

    WS --> WR
    DS --> WR
    DS --> TR
    DS --> LER

    TS -->|1. Lock Ordenado| WR
    TS -->|2. Registra Transação| TR
    TS -->|3. Lança Débito e Crédito| LER
    TS -->|4. Salva Cache Idempotente| IR
```

### 1. Prevenção de Deadlocks por Ordenação de Locks
Quando duas threads tentam transferir valores mutuamente entre duas contas simultaneamente (ex: Conta A para Conta B e Conta B para Conta A), a aquisição desordenada de locks em bancos relacionais resulta em **Deadlock**.
No Mini Ledger, os identificadores são ordenados antes da consulta `SELECT ... FOR UPDATE`:

```java
// Ordenação determinística universal: thread bloqueia sempre o menor UUID primeiro
UUID firstId  = sourceId.compareTo(targetId) < 0 ? sourceId : targetId;
UUID secondId = sourceId.compareTo(targetId) < 0 ? targetId : sourceId;

Wallet firstWallet  = walletRepository.findByIdForUpdate(firstId).orElseThrow(...);
Wallet secondWallet = walletRepository.findByIdForUpdate(secondId).orElseThrow(...);
```
> Isso elimina a possibilidade de abraço mortal (*circular wait*) a nível de desenho matemático.

### 2. Controle de Idempotência Atômico
- O cliente envia obrigatoriamente o cabeçalho `Idempotency-Key: <UUID>`.
- Caso a chave já tenha sido processada com sucesso (`COMPLETED`), o motor retorna o payload em cache com status `200 OK` sem debitar o saldo novamente.
- Caso a chave esteja em processamento simultâneo (`PROCESSING`), o motor retorna `409 Conflict`.
- A escrita na tabela `idempotency_keys` e os lançamentos no ledger ocorrem dentro da mesma transação ACID do Spring (`@Transactional`).

### 3. Partidas Dobradas e Conta Técnica
Para cash-in e aportes de liquidez, o sistema utiliza a conta técnica imutável `SYSTEM_RESERVE` (`UUID: 00000000-0000-0000-0000-000000000000`). Todas as operações geram pares balanceados:
$$\sum \text{Lançamentos} = \text{Lançamento}_{\text{Débito}} (-X) + \text{Lançamento}_{\text{Crédito}} (+X) = 0$$

---

## 🧪 Cenários de Estresse e Concorrência (Critérios de Aceite do PRD)

A aplicação conta com testes de concorrência e estresse que validam as garantias financeiras:

| Cenário de Teste | Condição Inicial | Disparo Concorrente | Resultado Verificado |
|---|---|---|---|
| **Cenário 1: Double Spending Prevention** | Carteira A: R$ 100,00<br>Carteira B: R$ 0,00 | **10 threads simultâneas** solicitando transferência de R$ 50,00 de A para B | ✅ **Exatamente 2 transações aprovadas** (200 OK)<br>✅ **8 transações rejeitadas com 422** (Saldo Insuficiente)<br>✅ Saldo A: R$ 0,00 \| Saldo B: R$ 100,00<br>✅ Soma total do Ledger rigorosamente `0` |
| **Cenário 2: Resiliência de Rede & Idempotência** | Transferência de R$ 30,00 com `Idempotency-Key: abc-123` | **5 requisições repetidas** consecutivas com a mesma chave | ✅ **Apenas 1 débito e 1 crédito** gerados no banco<br>✅ Todas as 5 respostas retornam o **mesmo `transaction_id`**<br>✅ Saldo debitado exatamente uma vez |

---

## 🚀 Como Executar (100% Conteinerizado com Docker)

Todo o ecossistema é orquestrado via [docker-compose.yml](docker-compose.yml), dispensando qualquer instalação local de JDK ou Maven na máquina host.

### Pré-requisitos
- [Docker](https://docs.docker.com/get-docker/) e [Docker Compose](https://docs.docker.com/compose/) instalados.

### 1. Iniciar a Aplicação, Frontend e Banco de Dados
```bash
docker compose up -d --build
```
Aguarde a subida dos containers:
- **Frontend Web:** [http://localhost:3001](http://localhost:3001)
- **Backend API:** [http://localhost:8080](http://localhost:8080)
- **Swagger UI:** [http://localhost:8080/swagger-ui.html](http://localhost:8080/swagger-ui.html)

### 2. Executar Todos os Testes Automatizados no Container
```bash
docker compose run --rm test
```
> Executa a suíte completa de **30 testes automatizados** (testes unitários com Mockito, slices de controller e testes de estresse de concorrência contra o container PostgreSQL).

### 3. Executar o Script de Testes no Terminal (Smoke & Concorrência)
```bash
./test_api.sh
```
> Executa diretamente no terminal a suíte automatizada via `curl` e `jq` com validações coloridas: smoke test de todas as rotas e os testes de estresse do PRD (10 requisições simultâneas de double spending e 5 retentativas com a mesma chave).
>
> **Execuções modulares opcionais:**
> ```bash
> ./test_api.sh smoke            # Valida fluxo funcional básico
> ./test_api.sh double-spending  # Valida concorrência massiva (Cenário 1)
> ./test_api.sh idempotency      # Valida resiliência de retentativas (Cenário 2)
> ```

---

## 💻 Frontend Web & Laboratório Interativo de Validação

O ecossistema conta com uma interface moderna em **React 18** com **Tailwind CSS**, desenhada no padrão Canvas Dark Fintech:

1. **Gestão de Carteiras & Operações:** Criação de carteiras digitais, depósitos primários com cálculo em centavos e transferências P2P atômicas com geração de chave de idempotência.
2. **Lab de Double Spending (Cenário 1 PRD):** Disparo em lote de **10 requisições concorrentes** via `Promise.all` demonstrando em tempo real que apenas 2 são aprovadas e 8 são rejeitadas por saldo insuficiente, com balanço contábil rigorosamente zero.
3. **Lab de Idempotência (Cenário 2 PRD):** Simulação de retentativas HTTP repetidas com a mesma chave, confirmando cache hit na mesma transação contábil.
4. **Extrato & Auditoria Contábil:** Tabela paginada de lançamentos *append-only* (débitos/créditos) com conciliação contábil em tempo real.

---

## 📖 Documentação da API e Endpoints

A documentação interativa completa gerada pelo Swagger / OpenAPI 3 está acessível em:
👉 **[http://localhost:8080/swagger-ui.html](http://localhost:8080/swagger-ui.html)**
👉 **Especificação JSON:** `http://localhost:8080/v3/api-docs`

### Resumo das Rotas

| Método | Endpoint | Cabeçalhos | Descrição | Status de Retorno |
|---|---|---|---|---|
| `GET` | `/api/v1/wallets` | — | Lista todas as carteiras cadastradas | `200 OK` |
| `POST` | `/api/v1/wallets` | `Content-Type: application/json` | Cria uma nova carteira digital | `201 Created`, `400`, `409` |
| `GET` | `/api/v1/wallets/{id}` | — | Consulta dados e saldo da carteira | `200 OK`, `404` |
| `POST` | `/api/v1/wallets/{id}/deposits` | `Content-Type: application/json` | Aporte primário de saldo (Cash-in) | `200 OK`, `400`, `404` |
| `POST` | `/api/v1/transfers` | `Idempotency-Key: <UUID>` | Transferência P2P atômica entre contas | `200 OK`, `400`, `404`, `409`, `422` |
| `GET` | `/api/v1/wallets/{id}/statement` | — | Extrato paginado com conciliação contábil | `200 OK`, `404` |

---

## 💡 Exemplos Rápidos de Uso via cURL

### 1. Criar uma Carteira
```bash
curl -s -X POST http://localhost:8080/api/v1/wallets \
  -H "Content-Type: application/json" \
  -d '{"user_id":"alberto_santos","asset_type":"BRL"}'
```

### 2. Realizar Aporte de Saldo (R$ 200,00 = 20.000 centavos)
```bash
curl -s -X POST http://localhost:8080/api/v1/wallets/<WALLET_ID>/deposits \
  -H "Content-Type: application/json" \
  -d '{"amount":20000}'
```

### 3. Transferir com Chave de Idempotência
```bash
curl -s -X POST http://localhost:8080/api/v1/transfers \
  -H "Content-Type: application/json" \
  -H "Idempotency-Key: c9b1deb4-3b7d-4bad-9bdd-2b0d7b3dcb6d" \
  -d '{"source_wallet_id":"<WALLET_ORIGEM_ID>","target_wallet_id":"<WALLET_DESTINO_ID>","amount":5000}'
```

### 4. Consultar Extrato Paginado
```bash
curl -s "http://localhost:8080/api/v1/wallets/<WALLET_ID>/statement?page=0&limit=20"
```

---

## 📊 Observabilidade e Cloud-Native (Kubernetes & Prometheus)

O Mini Ledger está pronto para operação em clusters de nuvem e Kubernetes:

- **Sonda de Liveness (K8s):**
  ```bash
  curl -s http://localhost:8080/actuator/health/liveness
  # {"status":"UP","components":{"livenessState":{"status":"UP"}}}
  ```
- **Sonda de Readiness (K8s com checagem ativa do PostgreSQL):**
  ```bash
  curl -s http://localhost:8080/actuator/health/readiness
  # {"status":"UP","components":{"db":{"status":"UP",...},"readinessState":{"status":"UP"}}}
  ```
- **Métricas no Formato de Coleta do Prometheus:**
  ```bash
  curl -s http://localhost:8080/actuator/prometheus
  ```
- **Catálogo de Métricas Gerais do Actuator:**
  ```bash
  curl -s http://localhost:8080/actuator/metrics
  ```

---

## 📂 Estrutura do Projeto

```
mini-ledger/
├── .agent/
│   └── skills/
│       └── java-spring-senior-dev/  # Skill com boas práticas de engenharia Java/Spring
├── assets/
│   └── banner.png                   # Banner em estilo Canvas Dark
├── backend/                         # Motor transacional em Java 25 & Spring Boot 4.1.2
│   ├── src/
│   │   ├── main/
│   │   │   ├── java/com/miniledger/
│   │   │   │   ├── MiniLedgerApplication.java
│   │   │   │   ├── config/          # OpenAPI/Swagger e WebCorsConfig
│   │   │   │   ├── controller/      # Endpoints REST e GlobalExceptionHandler (RFC 7807)
│   │   │   │   ├── dto/             # Records imutáveis com anotações @Schema
│   │   │   │   ├── entity/          # Entidades JPA com métodos de negócio (sem Lombok)
│   │   │   │   ├── exception/       # Exceções de negócio controladas
│   │   │   │   ├── repository/      # Spring Data JPA com locks pessimistas (PESSIMISTIC_WRITE)
│   │   │   │   └── service/         # Lógica transacional, ordenação de locks e partidas dobradas
│   │   │   └── resources/
│   │   │       ├── application.yml  # Configurações de banco, Actuator e Virtual Threads
│   │   │       └── db/migration/    # Migrações Flyway (V1__init_schema.sql, V2__seed_system_reserve.sql)
│   │   └── test/
│   │       ├── java/com/miniledger/
│   │       │   ├── concurrency/     # Testes de estresse de double spending e idempotência
│   │       │   ├── controller/      # Testes slice de controllers com MockMvc
│   │       │   └── service/         # Testes unitários com Mockito cobrindo 100% dos use-cases
│   │       └── resources/
│   │           └── application.yml
│   ├── pom.xml                      # Dependências Maven (Java 25 / Spring Boot 4.1.2)
│   └── Dockerfile                   # Multi-stage build (Maven Alpine + Temurin JRE Alpine)
├── frontend/                        # Interface Web em React 18 & Tailwind CSS
│   ├── src/
│   │   ├── components/              # Navbar, MetricCards, WalletList, Modais e Labs
│   │   ├── services/                # Cliente de API e tratamento de erros
│   │   ├── utils/                   # Formatadores de moeda (BRL), centavos e UUIDs
│   │   ├── App.jsx                  # Dashboard e navegação principal
│   │   └── main.jsx
│   ├── nginx.conf                   # Servidor web e reverse proxy para backend
│   ├── Dockerfile                   # Multi-stage build (Node 20 Alpine + Nginx Alpine)
│   ├── package.json
│   ├── tailwind.config.js
│   └── vite.config.js
├── docker-compose.yml               # Orquestração do postgres, app, frontend e test runner
├── mini_ledger_prd.md               # Product Requirements Document
├── scripts/
│   └── test_e2e.sh                  # Suíte de testes automatizados e concorrência no terminal
├── test_api.sh                      # Atalho executável para test_e2e.sh
└── README.md
```

---

## 📄 Licença

Este projeto é distribuído sob os termos da licença [Apache 2.0](LICENSE).

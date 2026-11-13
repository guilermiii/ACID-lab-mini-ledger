#!/usr/bin/env bash
# ==============================================================================
# Mini Ledger — End-to-End & Concurrency Terminal Test Suite
#
# Valida operações financeiras, controle estrito de saldo, partidas dobradas
# e os dois cenários de estresse do PRD (Double Spending e Idempotência).
# ==============================================================================

set -euo pipefail

API_URL="${API_URL:-http://localhost:8080}"

# Cores ANSI
GREEN='\033[0;32m'
RED='\033[0;31m'
YELLOW='\033[1;33m'
CYAN='\033[0;36m'
BLUE='\033[0;34m'
PURPLE='\033[0;35m'
BOLD='\033[1m'
NC='\033[0m' # No Color

PASSED_COUNT=0
FAILED_COUNT=0

log_header() {
    echo -e "\n${BOLD}${CYAN}======================================================================${NC}"
    echo -e "${BOLD}${CYAN}  $1${NC}"
    echo -e "${BOLD}${CYAN}======================================================================${NC}"
}

log_step() {
    echo -e "\n${BOLD}${BLUE}==>${NC} ${BOLD}$1${NC}"
}

log_info() {
    echo -e "    ${YELLOW}ℹ${NC} $1"
}

log_pass() {
    echo -e "    ${GREEN}✔ [PASS]${NC} $1"
    PASSED_COUNT=$((PASSED_COUNT + 1))
}

log_fail() {
    echo -e "    ${RED}✖ [FAIL]${NC} $1"
    FAILED_COUNT=$((FAILED_COUNT + 1))
}

generate_uuid() {
    if [ -f /proc/sys/kernel/random/uuid ]; then
        cat /proc/sys/kernel/random/uuid
    elif command -v uuidgen >/dev/null 2>&1; then
        uuidgen | tr '[:upper:]' '[:lower:]'
    else
        python3 -c 'import uuid; print(uuid.uuid4())'
    fi
}

format_cents() {
    local cents=$1
    local is_neg=""
    if [ "$cents" -lt 0 ]; then
        is_neg="-"
        cents=$(( -cents ))
    fi
    local reals=$(( cents / 100 ))
    local rem=$(( cents % 100 ))
    printf "%sR$ %d,%02d" "$is_neg" "$reals" "$rem"
}

check_dependencies() {
    if ! command -v curl >/dev/null 2>&1; then
        echo -e "${RED}Erro: 'curl' é obrigatório para executar este script.${NC}"
        exit 1
    fi
    if ! command -v jq >/dev/null 2>&1; then
        echo -e "${RED}Erro: 'jq' é obrigatório para o parse de JSON.${NC}"
        exit 1
    fi
}

# ==============================================================================
# 1. Smoke Test (Fluxo Funcional Completo)
# ==============================================================================
run_smoke_test() {
    log_header "1. SMOKE TEST — Fluxo Funcional Básico da API"

    # 1.1 Health Check
    log_step "1.1 Verificando saúde da aplicação (/actuator/health)"
    local health_resp
    health_resp=$(curl -s "${API_URL}/actuator/health" || echo "FAILED")
    local health_status
    health_status=$(echo "$health_resp" | jq -r '.status // empty')

    if [ "$health_status" = "UP" ]; then
        log_pass "Actuator Health status: UP"
    else
        log_fail "Actuator Health não respondeu UP: $health_resp"
    fi

    # 1.2 Criação de Carteiras
    local user_a="user_smoke_a_$(date +%s%N | cut -b14-19)"
    local user_b="user_smoke_b_$(date +%s%N | cut -b14-19)"

    log_step "1.2 Criando Carteira A ($user_a)"
    local create_a_resp
    create_a_resp=$(curl -s -X POST "${API_URL}/api/v1/wallets" \
        -H "Content-Type: application/json" \
        -d "{\"user_id\":\"$user_a\",\"asset_type\":\"BRL\"}")
    local wallet_a_id
    wallet_a_id=$(echo "$create_a_resp" | jq -r '.wallet_id // empty')

    if [ -n "$wallet_a_id" ] && [ "$wallet_a_id" != "null" ]; then
        log_pass "Carteira A criada: $wallet_a_id (user: $user_a)"
    else
        log_fail "Falha ao criar Carteira A: $create_a_resp"
        return 1
    fi

    log_step "1.3 Criando Carteira B ($user_b)"
    local create_b_resp
    create_b_resp=$(curl -s -X POST "${API_URL}/api/v1/wallets" \
        -H "Content-Type: application/json" \
        -d "{\"user_id\":\"$user_b\",\"asset_type\":\"BRL\"}")
    local wallet_b_id
    wallet_b_id=$(echo "$create_b_resp" | jq -r '.wallet_id // empty')

    if [ -n "$wallet_b_id" ] && [ "$wallet_b_id" != "null" ]; then
        log_pass "Carteira B criada: $wallet_b_id (user: $user_b)"
    else
        log_fail "Falha ao criar Carteira B: $create_b_resp"
        return 1
    fi

    # 1.4 Depósito Primário (Cash-in)
    log_step "1.4 Realizando aporte primário de R$ 200,00 (20.000 centavos) na Carteira A"
    local deposit_resp
    deposit_resp=$(curl -s -X POST "${API_URL}/api/v1/wallets/${wallet_a_id}/deposits" \
        -H "Content-Type: application/json" \
        -d '{"amount":20000}')
    local balance_after_dep
    balance_after_dep=$(echo "$deposit_resp" | jq -r '.balance // empty')

    if [ "$balance_after_dep" = "20000" ]; then
        log_pass "Aporte creditado com sucesso. Saldo Carteira A: $(format_cents 20000)"
    else
        log_fail "Saldo incorreto após aporte: esperado 20000, recebido $balance_after_dep"
    fi

    # 1.5 Transferência P2P com Idempotency-Key
    local tx_idemp_key
    tx_idemp_key=$(generate_uuid)
    log_step "1.5 Transferindo R$ 75,00 (7.500 centavos) de A para B (Idempotency-Key: $tx_idemp_key)"

    local transfer_resp
    transfer_resp=$(curl -s -X POST "${API_URL}/api/v1/transfers" \
        -H "Content-Type: application/json" \
        -H "Idempotency-Key: $tx_idemp_key" \
        -d "{\"source_wallet_id\":\"$wallet_a_id\",\"target_wallet_id\":\"$wallet_b_id\",\"amount\":7500}")
    local tx_id
    tx_id=$(echo "$transfer_resp" | jq -r '.transaction_id // empty')
    local tx_status
    tx_status=$(echo "$transfer_resp" | jq -r '.status // empty')

    if [ "$tx_status" = "SUCCESS" ] && [ -n "$tx_id" ]; then
        log_pass "Transferência P2P aprovada: TX=$tx_id, Status=$tx_status"
    else
        log_fail "Falha na transferência P2P: $transfer_resp"
    fi

    # 1.6 Validação dos Saldos Finais
    log_step "1.6 Verificando saldos pós-transferência"
    local wallet_a_get
    wallet_a_get=$(curl -s "${API_URL}/api/v1/wallets/${wallet_a_id}")
    local bal_a
    bal_a=$(echo "$wallet_a_get" | jq -r '.balance // empty')

    local wallet_b_get
    wallet_b_get=$(curl -s "${API_URL}/api/v1/wallets/${wallet_b_id}")
    local bal_b
    bal_b=$(echo "$wallet_b_get" | jq -r '.balance // empty')

    if [ "$bal_a" = "12500" ]; then
        log_pass "Saldo Carteira A conferido: $(format_cents 12500) (esperado 12.500 centavos)"
    else
        log_fail "Saldo Carteira A divergente: esperado 12500, obtido $bal_a"
    fi

    if [ "$bal_b" = "7500" ]; then
        log_pass "Saldo Carteira B conferido: $(format_cents 7500) (esperado 7.500 centavos)"
    else
        log_fail "Saldo Carteira B divergente: esperado 7500, obtido $bal_b"
    fi

    # 1.7 Extrato Paginado
    log_step "1.7 Consultando extrato da Carteira A (/api/v1/wallets/{id}/statement)"
    local statement_resp
    statement_resp=$(curl -s "${API_URL}/api/v1/wallets/${wallet_a_id}/statement?page=0&limit=20")
    local total_entries
    total_entries=$(echo "$statement_resp" | jq -r '.entries | length')
    local cons_bal
    cons_bal=$(echo "$statement_resp" | jq -r '.consolidated_balance // empty')

    if [ "$total_entries" = "2" ] && [ "$cons_bal" = "12500" ]; then
        log_pass "Extrato validado: 2 lançamentos (Aporte CREDIT + Transferência DEBIT), saldo conciliado: $(format_cents 12500)"
    else
        log_fail "Divergência no extrato: lançamentos=$total_entries, saldo_consolidado=$cons_bal"
    fi

    # 1.8 Listagem Geral de Carteiras
    log_step "1.8 Listando todas as carteiras (/api/v1/wallets)"
    local wallets_list
    wallets_list=$(curl -s "${API_URL}/api/v1/wallets")
    local list_count
    list_count=$(echo "$wallets_list" | jq -r 'length // 0')

    if [ "$list_count" -ge 2 ]; then
        log_pass "Listagem de carteiras retornou $list_count registros com sucesso"
    else
        log_fail "Listagem de carteiras retornou menos de 2 registros: $wallets_list"
    fi
}

# ==============================================================================
# 2. Cenário 1 PRD: Condição de Corrida & Double Spending
# ==============================================================================
run_double_spending_test() {
    log_header "2. CENÁRIO 1 PRD — Prevenção Absoluta de Double Spending (10 Threads Concorrentes)"

    local ds_user_a="user_cli_dsa_$(date +%s%N | cut -b14-19)"
    local ds_user_b="user_cli_dsb_$(date +%s%N | cut -b14-19)"

    log_step "2.1 Inicializando Carteiras de Teste para o Cenário 1"
    local resp_a
    resp_a=$(curl -s -X POST "${API_URL}/api/v1/wallets" \
        -H "Content-Type: application/json" \
        -d "{\"user_id\":\"$ds_user_a\",\"asset_type\":\"BRL\"}")
    local dsa_id
    dsa_id=$(echo "$resp_a" | jq -r '.wallet_id')

    local resp_b
    resp_b=$(curl -s -X POST "${API_URL}/api/v1/wallets" \
        -H "Content-Type: application/json" \
        -d "{\"user_id\":\"$ds_user_b\",\"asset_type\":\"BRL\"}")
    local dsb_id
    dsb_id=$(echo "$resp_b" | jq -r '.wallet_id')

    # Aporte de R$ 100,00 na Carteira A
    curl -s -X POST "${API_URL}/api/v1/wallets/${dsa_id}/deposits" \
        -H "Content-Type: application/json" \
        -d '{"amount":10000}' > /dev/null

    log_info "Condição Inicial Configurada:"
    log_info "Carteira A ($ds_user_a): Saldo = $(format_cents 10000) (10.000 centavos)"
    log_info "Carteira B ($ds_user_b): Saldo = $(format_cents 0) (0 centavos)"

    log_step "2.2 Disparando simultaneamente 10 requisições HTTP de R$ 50,00 de A para B"
    local tmp_dir
    tmp_dir=$(mktemp -d)

    for i in $(seq 1 10); do
        (
            local idemp_key
            idemp_key=$(generate_uuid)
            local http_code
            http_code=$(curl -s -o "${tmp_dir}/body_${i}.json" -w "%{http_code}" -X POST "${API_URL}/api/v1/transfers" \
                -H "Content-Type: application/json" \
                -H "Idempotency-Key: ${idemp_key}" \
                -d "{\"source_wallet_id\":\"${dsa_id}\",\"target_wallet_id\":\"${dsb_id}\",\"amount\":5000}")
            echo "$http_code" > "${tmp_dir}/status_${i}.txt"
        ) &
    done

    # Aguarda todas as 10 requisições concorrentes terminarem
    wait

    # Contabiliza os resultados HTTP
    local count_200=0
    local count_422=0
    local count_other=0

    echo -e "\n    ${BOLD}Resultado por Thread Concorrente:${NC}"
    for i in $(seq 1 10); do
        local code
        code=$(cat "${tmp_dir}/status_${i}.txt" 2>/dev/null || echo "000")
        if [ "$code" = "200" ]; then
            count_200=$((count_200 + 1))
            local tx
            tx=$(jq -r '.transaction_id // empty' "${tmp_dir}/body_${i}.json" 2>/dev/null || echo "-")
            echo -e "      Thread #${i}: ${GREEN}HTTP $code OK${NC} (TX: ${tx:0:8}...)"
        elif [ "$code" = "422" ]; then
            count_422=$((count_422 + 1))
            echo -e "      Thread #${i}: ${YELLOW}HTTP $code Unprocessable Entity${NC} (Saldo Insuficiente)"
        else
            count_other=$((count_other + 1))
            echo -e "      Thread #${i}: ${RED}HTTP $code Erro Inesperado${NC}"
        fi
    done

    rm -rf "$tmp_dir"

    log_step "2.3 Validando Critérios de Aceite do PRD"

    # Critério 1: Exatamente 2 aprovadas
    if [ "$count_200" -eq 2 ]; then
        log_pass "Exatamente 2 requisições aprovadas com HTTP 200 (Total creditado: $(format_cents 10000))"
    else
        log_fail "Esperado exatamente 2 requisições aprovadas, obtido: $count_200"
    fi

    # Critério 2: Exatamente 8 rejeitadas por saldo insuficiente
    if [ "$count_422" -eq 8 ]; then
        log_pass "Exatamente 8 requisições rejeitadas com HTTP 422 (Saldo Insuficiente)"
    else
        log_fail "Esperado exatamente 8 rejeições por saldo insuficiente, obtido: $count_422"
    fi

    # Critério 3: Outros erros deve ser 0
    if [ "$count_other" -eq 0 ]; then
        log_pass "Zero erros de concorrência inesperados ou falhas de travamento (409/500)"
    else
        log_fail "Ocorreram $count_other erros inesperados no disparo concorrente"
    fi

    # Critério 4: Saldos finais
    local final_dsa
    final_dsa=$(curl -s "${API_URL}/api/v1/wallets/${dsa_id}" | jq -r '.balance')
    local final_dsb
    final_dsb=$(curl -s "${API_URL}/api/v1/wallets/${dsb_id}" | jq -r '.balance')

    if [ "$final_dsa" = "0" ]; then
        log_pass "Saldo final Carteira A esgotado: $(format_cents 0) (0 centavos)"
    else
        log_fail "Saldo final Carteira A incorreto: esperado 0, obtido $final_dsa"
    fi

    if [ "$final_dsb" = "10000" ]; then
        log_pass "Saldo final Carteira B exato: $(format_cents 10000) (10.000 centavos)"
    else
        log_fail "Saldo final Carteira B incorreto: esperado 10000, obtido $final_dsb"
    fi
}

# ==============================================================================
# 3. Cenário 2 PRD: Resiliência de Rede & Idempotência
# ==============================================================================
run_idempotency_test() {
    log_header "3. CENÁRIO 2 PRD — Resiliência de Rede & Idempotência Transacional"

    local id_user_a="user_cli_ida_$(date +%s%N | cut -b14-19)"
    local id_user_b="user_cli_idb_$(date +%s%N | cut -b14-19)"

    log_step "3.1 Inicializando Carteiras de Teste para Idempotência"
    local resp_a
    resp_a=$(curl -s -X POST "${API_URL}/api/v1/wallets" \
        -H "Content-Type: application/json" \
        -d "{\"user_id\":\"$id_user_a\",\"asset_type\":\"BRL\"}")
    local ida_id
    ida_id=$(echo "$resp_a" | jq -r '.wallet_id')

    local resp_b
    resp_b=$(curl -s -X POST "${API_URL}/api/v1/wallets" \
        -H "Content-Type: application/json" \
        -d "{\"user_id\":\"$id_user_b\",\"asset_type\":\"BRL\"}")
    local idb_id
    idb_id=$(echo "$resp_b" | jq -r '.wallet_id')

    # Aporte de R$ 100,00 na Carteira A
    curl -s -X POST "${API_URL}/api/v1/wallets/${ida_id}/deposits" \
        -H "Content-Type: application/json" \
        -d '{"amount":10000}' > /dev/null

    log_info "Carteira A configurada com $(format_cents 10000)"

    local fixed_idemp_key="cli-idemp-$(date +%s%N | cut -b12-19)"
    log_step "3.2 Disparando 5 requisições consecutivas de R$ 30,00 com a mesma chave: $fixed_idemp_key"

    local tx_ids=()
    local all_200=true

    for i in $(seq 1 5); do
        local resp
        resp=$(curl -s -X POST "${API_URL}/api/v1/transfers" \
            -H "Content-Type: application/json" \
            -H "Idempotency-Key: ${fixed_idemp_key}" \
            -d "{\"source_wallet_id\":\"${ida_id}\",\"target_wallet_id\":\"${idb_id}\",\"amount\":3000}")
        local current_tx
        current_tx=$(echo "$resp" | jq -r '.transaction_id // empty')
        local current_status
        current_status=$(echo "$resp" | jq -r '.status // empty')

        if [ "$current_status" = "SUCCESS" ] && [ -n "$current_tx" ]; then
            tx_ids+=("$current_tx")
            if [ "$i" -eq 1 ]; then
                echo -e "      Chamada #1: ${GREEN}200 OK${NC} &bull; 1ª Execução (Escrita no Ledger: TX=$current_tx)"
            else
                echo -e "      Chamada #${i}: ${CYAN}200 OK${NC} &bull; Cache Hit Idempotente (Retornou TX=$current_tx)"
            fi
        else
            all_200=false
            echo -e "      Chamada #${i}: ${RED}Falha${NC} ($resp)"
        fi
    done

    log_step "3.3 Validando Critérios de Idempotência"

    # Critério 1: Todas as 5 retornaram 200
    if [ "$all_200" = true ] && [ "${#tx_ids[@]}" -eq 5 ]; then
        log_pass "Todas as 5 chamadas retornaram HTTP 200 com status SUCCESS"
    else
        log_fail "Nem todas as chamadas retornaram sucesso"
    fi

    # Critério 2: Todos os transaction_id são rigorosamente idênticos
    local first_tx="${tx_ids[0]:-}"
    local all_match=true
    for tx in "${tx_ids[@]}"; do
        if [ "$tx" != "$first_tx" ]; then
            all_match=false
            break
        fi
    done

    if [ "$all_match" = true ] && [ -n "$first_tx" ]; then
        log_pass "Todas as 5 respostas retornaram o mesmo transaction_id ($first_tx)"
    else
        log_fail "Os transaction_id divergiram entre as retentativas: ${tx_ids[*]}"
    fi

    # Critério 3: O saldo foi debitado exatamente UMA vez (de 10.000 para 7.000)
    local final_ida
    final_ida=$(curl -s "${API_URL}/api/v1/wallets/${ida_id}" | jq -r '.balance')
    local final_idb
    final_idb=$(curl -s "${API_URL}/api/v1/wallets/${idb_id}" | jq -r '.balance')

    if [ "$final_ida" = "7000" ]; then
        log_pass "Saldo Carteira A debitado exatamente uma vez: $(format_cents 7000) (esperado 7.000 centavos)"
    else
        log_fail "Saldo Carteira A debitado incorretamente: esperado 7000, obtido $final_ida"
    fi

    if [ "$final_idb" = "3000" ]; then
        log_pass "Saldo Carteira B creditado exatamente uma vez: $(format_cents 3000) (esperado 3.000 centavos)"
    else
        log_fail "Saldo Carteira B creditado incorretamente: esperado 3000, obtido $final_idb"
    fi
}

# ==============================================================================
# Execução Principal e Resumo
# ==============================================================================
main() {
    check_dependencies

    echo -e "${BOLD}${PURPLE}"
    echo "  __  __ _       _   _              _                 "
    echo " |  \/  (_)_ __ (_) | |    ___   __| | __ _  ___ _ __ "
    echo " | |\/| | | '_ \| | | |   / _ \ / _\` |/ _\` |/ _ \ '__|"
    echo " | |  | | | | | | | | |__|  __/| (_| | (_| |  __/ |   "
    echo " |_|  |_|_|_| |_|_| |_____\___| \__,_|\__, |\___|_|   "
    echo "                                      |___/           "
    echo -e "${NC}"
    echo -e " Alvo do Teste: ${BOLD}${CYAN}${API_URL}${NC}"
    echo -e " Data / Hora:   $(date '+%d/%m/%Y %H:%M:%S')"

    local mode="${1:-all}"

    case "$mode" in
        smoke)
            run_smoke_test
            ;;
        double-spending|concurrency)
            run_double_spending_test
            ;;
        idempotency)
            run_idempotency_test
            ;;
        all)
            run_smoke_test
            run_double_spending_test
            run_idempotency_test
            ;;
        *)
            echo -e "${RED}Modo desconhecido: '$mode'${NC}"
            echo -e "Uso: $0 [all|smoke|double-spending|idempotency]"
            exit 1
            ;;
    esac

    # Resumo Final
    echo -e "\n${BOLD}${CYAN}======================================================================${NC}"
    echo -e "${BOLD}                       RELATÓRIO FINAL DE TESTES                      ${NC}"
    echo -e "${BOLD}${CYAN}======================================================================${NC}"
    echo -e "  Testes Aprovados: ${GREEN}${BOLD}${PASSED_COUNT}${NC}"
    echo -e "  Testes Falhados:  ${RED}${BOLD}${FAILED_COUNT}${NC}"

    if [ "$FAILED_COUNT" -eq 0 ]; then
        echo -e "\n  ${GREEN}${BOLD}✔ TODOS OS TESTES PASSARAM COM SUCESSO! (100% CONFORME PRD)${NC}\n"
        exit 0
    else
        echo -e "\n  ${RED}${BOLD}✖ OCORRERAM FALHAS NOS TESTES. VERIFIQUE OS LOGS ACIMA.${NC}\n"
        exit 1
    fi
}

main "$@"

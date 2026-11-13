package com.miniledger.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;
import java.util.UUID;

@Schema(description = "Extrato contábil cronológico paginado e saldo consolidado")
public record StatementResponse(
        @JsonProperty("wallet_id")
        @Schema(description = "UUID da carteira consultada", example = "3fa85f64-5717-4562-b3fc-2c963f66afa6")
        UUID walletId,

        @JsonProperty("consolidated_balance")
        @Schema(description = "Saldo consolidado equivalente à soma de todos os lançamentos históricos", example = "6500")
        Long consolidatedBalance,

        @JsonProperty("page")
        @Schema(description = "Número da página atual (0-indexed)", example = "0")
        int page,

        @JsonProperty("limit")
        @Schema(description = "Quantidade de lançamentos por página", example = "20")
        int limit,

        @JsonProperty("total_elements")
        @Schema(description = "Total de lançamentos contábeis registrados", example = "2")
        long totalElements,

        @JsonProperty("total_pages")
        @Schema(description = "Total de páginas disponíveis", example = "1")
        int totalPages,

        @JsonProperty("entries")
        @Schema(description = "Lista dos lançamentos contábeis ordenados do mais recente ao mais antigo")
        List<LedgerEntryResponse> entries
) {
}

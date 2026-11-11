package com.miniledger.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;
import java.util.UUID;

public record StatementResponse(
        @JsonProperty("wallet_id")
        UUID walletId,

        @JsonProperty("consolidated_balance")
        Long consolidatedBalance,

        @JsonProperty("page")
        int page,

        @JsonProperty("limit")
        int limit,

        @JsonProperty("total_elements")
        long totalElements,

        @JsonProperty("total_pages")
        int totalPages,

        @JsonProperty("entries")
        List<LedgerEntryResponse> entries
) {
}

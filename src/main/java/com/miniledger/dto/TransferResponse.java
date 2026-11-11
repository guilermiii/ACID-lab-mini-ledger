package com.miniledger.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.Instant;
import java.util.UUID;

public record TransferResponse(
        @JsonProperty("transaction_id")
        UUID transactionId,

        @JsonProperty("source_wallet_id")
        UUID sourceWalletId,

        @JsonProperty("target_wallet_id")
        UUID targetWalletId,

        @JsonProperty("amount")
        Long amount,

        @JsonProperty("status")
        String status,

        @JsonProperty("created_at")
        Instant createdAt
) {
}

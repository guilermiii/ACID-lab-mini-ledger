package com.miniledger.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.miniledger.entity.EntryType;
import com.miniledger.entity.LedgerEntry;

import java.time.Instant;
import java.util.UUID;

public record LedgerEntryResponse(
        @JsonProperty("entry_id")
        UUID entryId,

        @JsonProperty("transaction_id")
        UUID transactionId,

        @JsonProperty("type")
        EntryType type,

        @JsonProperty("amount")
        Long amount,

        @JsonProperty("counterpart_wallet_id")
        UUID counterpartWalletId,

        @JsonProperty("created_at")
        Instant createdAt
) {
    public static LedgerEntryResponse from(LedgerEntry entry) {
        return new LedgerEntryResponse(
                entry.getId(),
                entry.getTransactionId(),
                entry.getType(),
                entry.getAmount(),
                entry.getCounterpartWalletId(),
                entry.getCreatedAt()
        );
    }
}

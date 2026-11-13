package com.miniledger.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.miniledger.entity.EntryType;
import com.miniledger.entity.LedgerEntry;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;
import java.util.UUID;

@Schema(description = "Registro de lançamento contábil individual no Ledger (Append-Only)")
public record LedgerEntryResponse(
        @JsonProperty("entry_id")
        @Schema(description = "Identificador único do lançamento contábil (UUID)", example = "3fa85f64-5717-4562-b3fc-2c963f66afa6")
        UUID entryId,

        @JsonProperty("transaction_id")
        @Schema(description = "Identificador da transação financeira vinculada", example = "4fa85f64-5717-4562-b3fc-2c963f66afa7")
        UUID transactionId,

        @JsonProperty("type")
        @Schema(description = "Tipo do lançamento (DEBIT ou CREDIT)", example = "CREDIT")
        EntryType type,

        @JsonProperty("amount")
        @Schema(description = "Valor monetário do lançamento em centavos", example = "5000")
        Long amount,

        @JsonProperty("counterpart_wallet_id")
        @Schema(description = "UUID da carteira de contrapartida", example = "00000000-0000-0000-0000-000000000000")
        UUID counterpartWalletId,

        @JsonProperty("created_at")
        @Schema(description = "Timestamp do lançamento contábil")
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

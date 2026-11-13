package com.miniledger.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;
import java.util.UUID;

@Schema(description = "Resultado de uma transferência P2P realizada com sucesso")
public record TransferResponse(
        @JsonProperty("transaction_id")
        @Schema(description = "UUID da transação contábil gerada", example = "3fa85f64-5717-4562-b3fc-2c963f66afa6")
        UUID transactionId,

        @JsonProperty("source_wallet_id")
        @Schema(description = "UUID da carteira de origem", example = "11111111-1111-1111-1111-111111111111")
        UUID sourceWalletId,

        @JsonProperty("target_wallet_id")
        @Schema(description = "UUID da carteira de destino", example = "22222222-2222-2222-2222-222222222222")
        UUID targetWalletId,

        @JsonProperty("amount")
        @Schema(description = "Valor transferido em centavos", example = "2500")
        Long amount,

        @JsonProperty("status")
        @Schema(description = "Status da transferência", example = "SUCCESS")
        String status,

        @JsonProperty("created_at")
        @Schema(description = "Timestamp da transação")
        Instant createdAt
) {
}

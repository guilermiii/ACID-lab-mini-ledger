package com.miniledger.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.miniledger.entity.Wallet;
import com.miniledger.entity.WalletStatus;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;
import java.util.UUID;

@Schema(description = "Dados consolidados de uma carteira digital")
public record WalletResponse(
        @JsonProperty("wallet_id")
        @Schema(description = "Identificador único da carteira (UUID)", example = "3fa85f64-5717-4562-b3fc-2c963f66afa6")
        UUID walletId,

        @JsonProperty("user_id")
        @Schema(description = "Identificador do usuário proprietário", example = "user_123")
        String userId,

        @JsonProperty("asset_type")
        @Schema(description = "Tipo de ativo ou moeda", example = "BRL")
        String assetType,

        @JsonProperty("status")
        @Schema(description = "Status da carteira", example = "ACTIVE")
        WalletStatus status,

        @JsonProperty("balance")
        @Schema(description = "Saldo operacional em centavos (ex: 1000 = R$ 10,00)", example = "10000")
        Long balance,

        @JsonProperty("created_at")
        @Schema(description = "Timestamp de criação")
        Instant createdAt
) {
    public static WalletResponse from(Wallet wallet) {
        return new WalletResponse(
                wallet.getId(),
                wallet.getUserId(),
                wallet.getAssetType(),
                wallet.getStatus(),
                wallet.getBalance(),
                wallet.getCreatedAt()
        );
    }
}

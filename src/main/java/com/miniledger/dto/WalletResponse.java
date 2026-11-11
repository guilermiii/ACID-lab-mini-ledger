package com.miniledger.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.miniledger.entity.Wallet;
import com.miniledger.entity.WalletStatus;

import java.time.Instant;
import java.util.UUID;

public record WalletResponse(
        @JsonProperty("wallet_id")
        UUID walletId,

        @JsonProperty("user_id")
        String userId,

        @JsonProperty("asset_type")
        String assetType,

        @JsonProperty("status")
        WalletStatus status,

        @JsonProperty("balance")
        Long balance,

        @JsonProperty("created_at")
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

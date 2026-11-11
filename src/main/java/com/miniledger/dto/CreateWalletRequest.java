package com.miniledger.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;

public record CreateWalletRequest(
        @NotBlank(message = "user_id é obrigatório")
        @JsonProperty("user_id")
        String userId,

        @JsonProperty("asset_type")
        String assetType
) {
    public CreateWalletRequest {
        if (assetType == null || assetType.isBlank()) {
            assetType = "BRL";
        }
    }
}

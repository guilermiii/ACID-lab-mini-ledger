package com.miniledger.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

@Schema(description = "Dados para criação de uma nova carteira digital")
public record CreateWalletRequest(
        @NotBlank(message = "user_id é obrigatório")
        @JsonProperty("user_id")
        @Schema(description = "Identificador único do usuário", example = "user_123")
        String userId,

        @JsonProperty("asset_type")
        @Schema(description = "Tipo de ativo ou moeda (padrão: BRL)", example = "BRL", defaultValue = "BRL")
        String assetType
) {
    public CreateWalletRequest {
        if (assetType == null || assetType.isBlank()) {
            assetType = "BRL";
        }
    }
}

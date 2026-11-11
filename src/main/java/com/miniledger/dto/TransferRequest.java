package com.miniledger.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.util.UUID;

@Schema(description = "Dados para realização de transferência P2P entre carteiras")
public record TransferRequest(
        @NotNull(message = "source_wallet_id é obrigatório")
        @JsonProperty("source_wallet_id")
        @Schema(description = "UUID da carteira de origem dos fundos", example = "11111111-1111-1111-1111-111111111111")
        UUID sourceWalletId,

        @NotNull(message = "target_wallet_id é obrigatório")
        @JsonProperty("target_wallet_id")
        @Schema(description = "UUID da carteira de destino dos fundos", example = "22222222-2222-2222-2222-222222222222")
        UUID targetWalletId,

        @NotNull(message = "amount é obrigatório")
        @Positive(message = "amount deve ser estritamente maior que zero")
        @JsonProperty("amount")
        @Schema(description = "Valor a ser transferido em centavos (ex: 2500 = R$ 25,00)", example = "2500")
        Long amount
) {
}

package com.miniledger.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.util.UUID;

public record TransferRequest(
        @NotNull(message = "source_wallet_id é obrigatório")
        @JsonProperty("source_wallet_id")
        UUID sourceWalletId,

        @NotNull(message = "target_wallet_id é obrigatório")
        @JsonProperty("target_wallet_id")
        UUID targetWalletId,

        @NotNull(message = "amount é obrigatório")
        @Positive(message = "amount deve ser estritamente maior que zero")
        @JsonProperty("amount")
        Long amount
) {
}

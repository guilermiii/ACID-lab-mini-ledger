package com.miniledger.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

@Schema(description = "Dados para aporte de saldo primário (Cash-in)")
public record DepositRequest(
        @NotNull(message = "amount é obrigatório")
        @Positive(message = "amount deve ser estritamente maior que zero")
        @JsonProperty("amount")
        @Schema(description = "Valor a ser depositado em centavos (ex: 5000 = R$ 50,00)", example = "5000")
        Long amount
) {
}

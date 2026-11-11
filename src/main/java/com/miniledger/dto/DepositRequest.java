package com.miniledger.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record DepositRequest(
        @NotNull(message = "amount é obrigatório")
        @Positive(message = "amount deve ser estritamente maior que zero")
        @JsonProperty("amount")
        Long amount
) {
}

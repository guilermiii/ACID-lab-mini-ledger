package com.miniledger.exception;

import java.util.UUID;

public class InsufficientFundsException extends BusinessException {
    public InsufficientFundsException(UUID walletId, long requestedAmount, long currentBalance) {
        super("Saldo insuficiente na carteira '%s'. Saldo atual: %d centavos, valor solicitado: %d centavos"
                .formatted(walletId, currentBalance, requestedAmount));
    }

    public InsufficientFundsException(String message) {
        super(message);
    }
}

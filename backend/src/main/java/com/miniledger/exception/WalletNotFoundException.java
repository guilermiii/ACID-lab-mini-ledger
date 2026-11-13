package com.miniledger.exception;

import java.util.UUID;

public class WalletNotFoundException extends BusinessException {
    public WalletNotFoundException(UUID walletId) {
        super("Carteira não encontrada para o id: " + walletId);
    }

    public WalletNotFoundException(String message) {
        super(message);
    }
}

package com.miniledger.exception;

public class WalletAlreadyExistsException extends BusinessException {
    public WalletAlreadyExistsException(String userId, String assetType) {
        super("Usuário '%s' já possui carteira ativa para o ativo '%s'".formatted(userId, assetType));
    }
}

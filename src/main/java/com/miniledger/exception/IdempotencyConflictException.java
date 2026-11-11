package com.miniledger.exception;

public class IdempotencyConflictException extends BusinessException {
    public IdempotencyConflictException(String key) {
        super("A requisição com Idempotency-Key '%s' já está em processamento concorrente".formatted(key));
    }
}

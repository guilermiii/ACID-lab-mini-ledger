package com.miniledger.exception;

public class InvalidTransferException extends BusinessException {
    public InvalidTransferException(String message) {
        super(message);
    }
}

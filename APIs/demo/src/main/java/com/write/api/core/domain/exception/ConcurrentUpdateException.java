package com.write.api.core.domain.exception;

/** O registro mudou desde a leitura: gravar agora apagaria a alteração do outro. */
public class ConcurrentUpdateException extends RuntimeException {
    public ConcurrentUpdateException(String message) {
        super(message);
    }
}

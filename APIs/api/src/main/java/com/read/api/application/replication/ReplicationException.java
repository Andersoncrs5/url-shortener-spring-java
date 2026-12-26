package com.read.api.application.replication;

/** A mudança não pôde ser aplicada; a mensagem segue para nova tentativa. */
public class ReplicationException extends RuntimeException {

    public ReplicationException(String message) {
        super(message);
    }

    public ReplicationException(String message, Throwable cause) {
        super(message, cause);
    }
}

package com.read.api.application.replication;

/** Porta: entende o formato em que o banco de escrita publica as mudanças. */
public interface ChangeEventReader {

    ChangeEvent read(String payload);
}

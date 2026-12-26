package com.read.api.application.replication;

import com.read.api.utils.result.Result;

/**
 * Leva as mudanças de uma tabela para o modelo de leitura. As operações são idempotentes: a mesma mudança pode
 * chegar mais de uma vez.
 */
public interface TableReplicator<T> {

    String table();

    Class<T> rowType();

    Result<?> upsert(T row);

    Result<?> delete(T row);
}

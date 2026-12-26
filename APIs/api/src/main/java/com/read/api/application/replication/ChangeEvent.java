package com.read.api.application.replication;

import java.util.List;

/**
 * Mudança confirmada no banco de escrita.
 *
 * @param committedAt instante do commit, em milissegundos
 */
public record ChangeEvent(String table, ChangeType type, long committedAt, List<Row> rows) {

    /** Linha da tabela, lida para o tipo que o replicador pedir. */
    public interface Row {
        <T> T as(Class<T> type);
    }
}

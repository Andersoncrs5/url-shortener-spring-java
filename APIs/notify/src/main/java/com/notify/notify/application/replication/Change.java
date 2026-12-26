package com.notify.notify.application.replication;

/**
 * Mudança confirmada no banco de escrita.
 *
 * @param row         linha depois da mudança ou, na remoção, a linha removida
 * @param committedAt instante do commit, em milissegundos
 */
public record Change<T>(T row, Long id, boolean deletion, long committedAt) {
}

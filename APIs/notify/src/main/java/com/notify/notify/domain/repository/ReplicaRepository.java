package com.notify.notify.domain.repository;

/**
 * Cópia local de uma tabela do serviço de escrita. As duas operações podem ser repetidas, e mudança mais velha que a
 * gravada é ignorada.
 *
 * @param <T> linha da tabela
 */
public interface ReplicaRepository<T> {

    /** @param committedAt instante do commit na origem, em milissegundos */
    void upsert(T row, long committedAt);

    void delete(Long id);
}

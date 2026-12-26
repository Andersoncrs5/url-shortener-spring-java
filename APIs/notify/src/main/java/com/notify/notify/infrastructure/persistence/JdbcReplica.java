package com.notify.notify.infrastructure.persistence;

import com.notify.notify.domain.repository.ReplicaRepository;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;
import org.springframework.jdbc.core.JdbcTemplate;

/** Gravação comum às cópias: insere ou atualiza, só quando a mudança não é mais velha que a gravada. */
abstract class JdbcReplica<T> implements ReplicaRepository<T> {

    protected final JdbcTemplate jdbc;
    private final String upsert;
    private final String delete;

    protected JdbcReplica(JdbcTemplate jdbc, String table, String... columns) {
        this.jdbc = jdbc;
        String names = String.join(", ", columns);
        String marks = "?, ".repeat(columns.length);
        // committed_at por último: as atribuições anteriores ainda comparam com o valor antigo.
        String updates = Arrays.stream(columns)
                .map(column -> column + " = IF(VALUES(committed_at) >= committed_at, VALUES(" + column + "), " + column + ")")
                .collect(Collectors.joining(", "));
        this.upsert = "INSERT INTO " + table + " (id, " + names + ", committed_at) VALUES (?, " + marks + "?) ON DUPLICATE KEY UPDATE "
                + updates + ", committed_at = GREATEST(committed_at, VALUES(committed_at))";
        this.delete = "DELETE FROM " + table + " WHERE id = ?";
    }

    protected abstract Object[] values(T row);

    protected abstract Long id(T row);

    @Override
    public void upsert(T row, long committedAt) {
        List<Object> values = new ArrayList<>(Arrays.asList(values(row)));
        values.addFirst(id(row));
        values.add(committedAt);
        jdbc.update(upsert, values.toArray());
    }

    @Override
    public void delete(Long id) {
        jdbc.update(delete, id);
    }
}

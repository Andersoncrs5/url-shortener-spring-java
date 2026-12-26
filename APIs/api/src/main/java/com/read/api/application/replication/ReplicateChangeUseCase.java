package com.read.api.application.replication;

import java.util.Optional;
import com.read.api.application.usecase.base.UseCase;
import com.read.api.utils.metrics.observed.ObservedMetric;
import com.read.api.utils.result.Result;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@UseCase
public class ReplicateChangeUseCase {

    private static final int NOT_FOUND = 404;

    private final ChangeEventReader reader;
    private final Map<String, TableReplicator<?>> replicators;

    public ReplicateChangeUseCase(ChangeEventReader reader, List<TableReplicator<?>> replicators) {
        this.reader = reader;
        this.replicators = replicators.stream().collect(Collectors.toMap(TableReplicator::table, Function.identity()));
    }

    @ObservedMetric("cdc.replicate")
    public Optional<ChangeEvent> execute(String payload) {
        Optional<ChangeEvent> event = reader.read(payload);
        event.ifPresent(this::apply);
        return event;
    }

    private void apply(ChangeEvent event) {
        TableReplicator<?> replicator = replicators.get(event.table());
        if (replicator == null) throw new ReplicationException("No replicator for table " + event.table());

        event.rows().forEach(row -> apply(replicator, event.type(), row));
    }

    private <T> void apply(TableReplicator<T> replicator, ChangeType type, ChangeEvent.Row row) {
        T value = row.as(replicator.rowType());
        Result<?> result = type == ChangeType.DELETE ? replicator.delete(value) : replicator.upsert(value);

        boolean alreadyGone = type == ChangeType.DELETE && result.getStatusCode() == NOT_FOUND;
        if (result.isFailure() && !alreadyGone) throw new ReplicationException(result.getMessage());
    }
}

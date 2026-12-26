package com.notify.notify.application.replication;

import com.notify.notify.domain.repository.ReplicaRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ReplicateChangeUseCase {

    @Transactional
    public <T> void execute(Change<T> change, ReplicaRepository<T> replica) {
        if (change.deletion()) replica.delete(change.id());
        else replica.upsert(change.row(), change.committedAt());
    }
}

package com.write.api.ports.out.repository;

import java.time.LocalDateTime;
import com.write.api.core.domain.enums.OutboxStatusEnum;
import com.write.api.core.domain.model.OutboxEventModel;
import com.write.api.ports.out.repository.shared.CrudRepository;

import java.util.List;
import java.util.Optional;

public interface IOutboxEventRepository extends CrudRepository<OutboxEventModel, Long> {
    Optional<OutboxEventModel> findByAggregateId(Long aggregateId);
    List<OutboxEventModel> saveAll(List<OutboxEventModel> items);
    /** PENDING, mais RETRYING cuja espera já venceu, do mais antigo para o mais novo. */
    List<OutboxEventModel> findReadyToPublish(LocalDateTime now, int limit);
    long countByStatus(OutboxStatusEnum status);
    List<OutboxEventModel> findByStatus(OutboxStatusEnum status, int limit);
}

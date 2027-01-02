package com.read.api.infrastructure.persistence.mongo;

import org.springframework.data.mongodb.repository.Query;
import com.read.api.domain.enums.UrlAccessRuleTypeEnum;
import com.read.api.infrastructure.persistence.entity.UrlAccessRuleEntity;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.time.LocalDateTime;
import java.util.List;

public interface MongoUrlAccessRuleRepository extends MongoRepository<UrlAccessRuleEntity, Long> {
    /**
     * EXPIRES_AT rules are returned even after the date, because it is when they start to block.
     */
    @Query("{ 'urlId': ?0, 'active': true, '$or': [ { 'expiresAt': null }, { 'expiresAt': { '$gt': ?1 } }, { 'type': 'EXPIRES_AT' } ] }")
    List<UrlAccessRuleEntity> findAllApplicable(Long urlId, LocalDateTime now);
    boolean existsByUrlIdAndTypeAndRuleValue(
            Long urlId,
            UrlAccessRuleTypeEnum type,
            String ruleValue
    );
}

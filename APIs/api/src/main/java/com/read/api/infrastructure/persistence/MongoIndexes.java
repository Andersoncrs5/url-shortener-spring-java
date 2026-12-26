package com.read.api.infrastructure.persistence;

import com.read.api.infrastructure.persistence.entity.DeadLetterEventEntity;
import com.read.api.infrastructure.persistence.entity.UrlAccessRuleEntity;
import com.read.api.infrastructure.persistence.entity.UrlEntity;
import com.read.api.infrastructure.persistence.entity.UrlRedirectRuleEntity;
import com.read.api.infrastructure.persistence.entity.UrlTagEntity;
import com.read.api.infrastructure.persistence.entity.UserEntity;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.stereotype.Component;
import jakarta.annotation.PostConstruct;
import org.springframework.data.mongodb.core.index.Index;
import org.springframework.data.mongodb.core.index.IndexDefinition;
import org.springframework.data.mongodb.core.index.PartialIndexFilter;

@Component
@RequiredArgsConstructor
public class MongoIndexes {

    private final MongoTemplate template;

    @PostConstruct
    void create() {
        // Uma etiqueta pode chegar antes da URL e criar o documento ainda sem código.
        ensure(UrlEntity.class, asc("shortCode").unique()
                .partial(PartialIndexFilter.of(Criteria.where("shortCode").exists(true))));
        ensure(UrlEntity.class, asc("userId").on("createdAt", Sort.Direction.DESC));
        ensure(UrlEntity.class, asc("tags"));
        ensure(UserEntity.class, asc("email"));
        ensure(UserEntity.class, asc("roles"));
        ensure(UrlTagEntity.class, asc("userId").on("name", Sort.Direction.ASC));
        ensure(UrlAccessRuleEntity.class, asc("urlId").on("active", Sort.Direction.ASC));
        ensure(UrlRedirectRuleEntity.class, asc("urlId").on("active", Sort.Direction.ASC));
        ensure(DeadLetterEventEntity.class, asc("status").on("nextRetryAt", Sort.Direction.ASC));
        ensure(DeadLetterEventEntity.class, asc("targetDlqTopic").on("eventId", Sort.Direction.ASC).unique());
    }

    private void ensure(Class<?> entity, IndexDefinition index) {
        template.indexOps(entity).createIndex(index);
    }

    private static Index asc(String field) {
        return new Index(field, Sort.Direction.ASC);
    }
}

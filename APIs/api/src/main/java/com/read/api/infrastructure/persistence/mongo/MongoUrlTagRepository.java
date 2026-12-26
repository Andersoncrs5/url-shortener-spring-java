package com.read.api.infrastructure.persistence.mongo;

import com.read.api.infrastructure.persistence.entity.UrlTagEntity;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface MongoUrlTagRepository extends MongoRepository<UrlTagEntity, Long> {
}

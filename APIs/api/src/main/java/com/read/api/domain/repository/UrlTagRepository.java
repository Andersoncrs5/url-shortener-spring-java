package com.read.api.domain.repository;

import com.read.api.api.dto.tag.UrlTagFilter;
import com.read.api.domain.model.UrlTagModel;
import com.read.api.domain.repository.base.BaseRepository;

public interface UrlTagRepository extends BaseRepository<UrlTagModel, Long, UrlTagFilter> {
    /** Dono nulo procura em todos. */
    boolean existsByName(String name, Long ownerId);
    boolean existsBySlug(String slug, Long ownerId);
}

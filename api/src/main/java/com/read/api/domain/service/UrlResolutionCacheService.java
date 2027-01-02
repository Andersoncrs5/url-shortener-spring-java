package com.read.api.domain.service;

import com.read.api.domain.model.UrlResolutionModel;

import java.util.Optional;

public interface UrlResolutionCacheService {
    Optional<UrlResolutionModel> find(String shortCode);

    void save(String shortCode, UrlResolutionModel resolution);

    void evict(String shortCode);
}

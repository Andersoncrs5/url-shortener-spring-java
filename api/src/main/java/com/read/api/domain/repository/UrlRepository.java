package com.read.api.domain.repository;

import com.read.api.domain.event.UrlClickedEvent;
import java.util.List;
import com.read.api.api.dto.url.UrlFilter;
import com.read.api.domain.model.UrlModel;
import com.read.api.domain.repository.base.BaseRepository;

import java.util.Optional;

public interface UrlRepository extends BaseRepository<UrlModel, Long, UrlFilter> {
    Optional<UrlModel> findByShortCode(String code);

    List<Long> findIdsByUserId(Long userId);

    boolean addTag(Long id, String tag);

    boolean removeTag(Long id, String tag);

    void incrementAccessRuleCount(Long id, int delta);

    void incrementRedirectRuleCount(Long id, int delta);

    /**
     * Counts the redirect only while the limit was not reached.
     *
     * @return false when the limit was already reached
     */
    boolean registerLimitedRedirect(Long id, long maxRedirects);

    void registerClick(UrlClickedEvent event);
}

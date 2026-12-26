package com.read.api.domain.repository;

import com.read.api.domain.enums.UrlAccessRuleTypeEnum;
import com.read.api.domain.redirect.Visitor;
import com.read.api.api.dto.url.UrlFilter;
import com.read.api.domain.model.UrlModel;
import com.read.api.domain.repository.base.BaseRepository;

import java.util.Optional;

public interface UrlRepository extends BaseRepository<UrlModel, Long, UrlFilter> {
    Optional<UrlModel> findByShortCode(String code);

    Optional<String> findShortCodeById(Long id);

    /**
     * Conta o clique em uma única operação.
     *
     * @param maxClicks limite, ou nulo
     * @return falso se o limite já foi atingido
     */
    boolean registerRedirect(Long urlId, Visitor visitor, Long maxClicks);

    void registerBlock(Long urlId, UrlAccessRuleTypeEnum rule);

    void addTag(Long urlId, String tag);

    void removeTag(Long urlId, String tag);

    void renameTag(Long userId, String from, String to);

    void dropTag(Long userId, String tag);

    void updateAccessRuleCount(Long urlId, long count);

    void updateRedirectRuleCount(Long urlId, long count);
}

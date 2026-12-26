package com.read.api.domain.repository;

import com.read.api.api.dto.urlAccessRule.UrlAccessRuleFilter;
import com.read.api.domain.enums.UrlAccessRuleTypeEnum;
import com.read.api.domain.model.UrlAccessRuleModel;
import com.read.api.domain.repository.base.BaseRepository;

import java.util.List;
import java.util.Optional;

public interface UrlAccessRuleRepository extends BaseRepository<UrlAccessRuleModel, Long, UrlAccessRuleFilter> {
    /** Regras ligadas da URL. Quem decide se ainda valem é a própria regra. */
    List<UrlAccessRuleModel> findAllByUrlId(Long urlId);

    long countByUrlId(Long urlId);
    boolean existsUnique(Long urlId, UrlAccessRuleTypeEnum type, String ruleValue);
    Optional<Long> findUrlIdById(Long id);
}

package com.read.api.api.controller.urlAccessRule;

import com.read.api.domain.enums.UrlAccessRuleTypeEnum;
import com.read.api.api.dto.urlAccessRule.UrlAccessRuleDTO;
import com.read.api.domain.model.UrlAccessRuleModel;
import com.read.api.infrastructure.mapper.CentralMapperConfig;
import org.mapstruct.Mapper;

@Mapper(componentModel = "spring", config = CentralMapperConfig.class)
public interface UrlAccessRuleMapperController {
    UrlAccessRuleDTO toDTO(UrlAccessRuleModel model);

    /** O valor da regra PASSWORD é a senha (ou o hash dela). */
    @org.mapstruct.AfterMapping
    default void hidePassword(@org.mapstruct.MappingTarget UrlAccessRuleDTO dto) {
        if (dto.getType() == UrlAccessRuleTypeEnum.PASSWORD) dto.setRuleValue(null);
    }
}

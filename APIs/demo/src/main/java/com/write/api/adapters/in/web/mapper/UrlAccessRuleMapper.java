package com.write.api.adapters.in.web.mapper;

import com.write.api.application.dto.urlAccessRule.UrlAccessRuleResponseDTO;
import com.write.api.core.domain.model.UrlAccessRuleModel;
import com.write.api.shared.mapper.config.CentralMapperConfig;
import com.write.api.core.domain.enums.UrlAccessRuleTypeEnum;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(
        imports = UrlAccessRuleTypeEnum.class,
        componentModel = "spring",
        config = CentralMapperConfig.class
)
public interface UrlAccessRuleMapper {

    /** O hash da senha não sai da API. */
    @Mapping(target = "ruleValue", expression = "java(model.getType() == UrlAccessRuleTypeEnum.PASSWORD ? null : model.getRuleValue())")
    UrlAccessRuleResponseDTO toDTO(UrlAccessRuleModel model);
}
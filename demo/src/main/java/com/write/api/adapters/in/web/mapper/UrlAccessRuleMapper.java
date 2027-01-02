package com.write.api.adapters.in.web.mapper;

import org.mapstruct.Mapping;
import com.write.api.application.dto.urlAccessRule.UrlAccessRuleResponseDTO;
import com.write.api.core.domain.model.UrlAccessRuleModel;
import com.write.api.shared.mapper.config.CentralMapperConfig;
import org.mapstruct.Mapper;

@Mapper(
        componentModel = "spring",
        config = CentralMapperConfig.class
)
public interface UrlAccessRuleMapper {

    @Mapping(target = "ruleValue", expression = "java(model.maskedRuleValue())")
    UrlAccessRuleResponseDTO toDTO(UrlAccessRuleModel model);
}
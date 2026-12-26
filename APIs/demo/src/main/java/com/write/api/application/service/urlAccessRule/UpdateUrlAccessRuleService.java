package com.write.api.application.service.urlAccessRule;

import com.write.api.application.dto.urlAccessRule.UpdateUrlAccessRuleDTO;
import com.write.api.application.mapper.urlAccessRule.UpdateUrlAccessRuleMapper;
import com.write.api.application.shared.Result;
import com.write.api.application.shared.annotations.TrackExecutionTime;
import com.write.api.core.domain.model.UrlAccessRuleModel;
import com.write.api.ports.in.urlAccessRule.UpdateUrlAccessRuleUseCase;
import com.write.api.ports.out.repository.IUrlAccessRuleRepository;
import com.write.api.shared.tx.ResultTransaction;
import com.write.api.core.domain.enums.UrlAccessRuleTypeEnum;
import lombok.AccessLevel;
import org.springframework.security.crypto.password.PasswordEncoder;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.validation.annotation.Validated;

@Slf4j
@Service
@Validated
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class UpdateUrlAccessRuleService implements UpdateUrlAccessRuleUseCase {

    IUrlAccessRuleRepository repository;
    UpdateUrlAccessRuleMapper mapper;
    PasswordEncoder passwordEncoder;

    @Override
    @ResultTransaction
    @TrackExecutionTime("url.access.update")
    public Result<UrlAccessRuleModel> execute(UpdateUrlAccessRuleDTO dto, Long id) {
        var rule = this.repository.findById(id).orElse(null);

        if (rule == null) return Result.failure("Url Access Rule not found", 404);

        UrlAccessRuleTypeEnum previousType = rule.getType();
        mapper.update(dto, rule);

        boolean changesRule = dto.type() != null || dto.ruleValue() != null || dto.expiresAt() != null;
        if (changesRule) {
            String problem = problemWith(dto, rule, previousType);
            if (problem != null) return Result.failure(problem, 400);
        }
        if (rule.getType() == UrlAccessRuleTypeEnum.PASSWORD && dto.ruleValue() != null) {
            rule.setRuleValue(passwordEncoder.encode(dto.ruleValue()));
        }

        UrlAccessRuleModel saved = repository.save(rule);

        return Result.success(saved, 200);
    }

    private static String problemWith(UpdateUrlAccessRuleDTO dto, UrlAccessRuleModel rule, UrlAccessRuleTypeEnum previousType) {
        boolean becamePassword = rule.getType() == UrlAccessRuleTypeEnum.PASSWORD && previousType != UrlAccessRuleTypeEnum.PASSWORD;
        // O valor antigo de outra regra viraria a senha sem ninguém perceber.
        if (becamePassword && dto.ruleValue() == null) return "Rule value is required";
        return UrlAccessRuleValidator.validate(rule.getType(), rule.getRuleValue(), rule.getExpiresAt()).orElse(null);
    }

}

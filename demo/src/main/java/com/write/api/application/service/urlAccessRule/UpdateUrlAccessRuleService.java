package com.write.api.application.service.urlAccessRule;

import com.write.api.core.domain.enums.UrlAccessRuleTypeEnum;
import org.springframework.security.crypto.password.PasswordEncoder;
import java.util.Optional;
import com.write.api.ports.in.permission.CheckUrlPermissionUseCase;
import com.write.api.application.dto.urlAccessRule.UpdateUrlAccessRuleDTO;
import com.write.api.application.mapper.urlAccessRule.UpdateUrlAccessRuleMapper;
import com.write.api.application.shared.Result;
import com.write.api.application.shared.annotations.TrackExecutionTime;
import com.write.api.core.domain.model.UrlAccessRuleModel;
import com.write.api.ports.in.urlAccessRule.UpdateUrlAccessRuleUseCase;
import com.write.api.ports.out.repository.IUrlAccessRuleRepository;
import com.write.api.shared.tx.ResultTransaction;
import lombok.AccessLevel;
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
    CheckUrlPermissionUseCase urlPermission;
    PasswordEncoder passwordEncoder;

    @Override
    @ResultTransaction
    @TrackExecutionTime("url.access.update")
    public Result<UrlAccessRuleModel> execute(UpdateUrlAccessRuleDTO dto, Long id, Long userId) {
        var rule = this.repository.findById(id).orElse(null);

        if (rule == null) return Result.failure("Url Access Rule not found", 404);

        Result<Void> permission = urlPermission.execute(rule.getUrlId(), userId);
        if (permission.isFailure()) return Result.failure(permission.getErrors(), permission.getStatusCode());

        boolean becamePassword = dto.type() == UrlAccessRuleTypeEnum.PASSWORD
                && rule.getType() != UrlAccessRuleTypeEnum.PASSWORD;

        if (becamePassword && dto.ruleValue() == null) {
            return Result.failure("PASSWORD requires a new rule value", 400);
        }

        mapper.update(dto, rule);

        if (dto.type() != null || dto.ruleValue() != null || dto.expiresAt() != null) {
            Optional<String> error = UrlAccessRuleValidator.validate(
                    rule.getType(),
                    rule.getRuleValue(),
                    rule.getExpiresAt()
            );

            if (error.isPresent()) return Result.failure(error.get(), 400);
        }

        if (rule.getType() == UrlAccessRuleTypeEnum.PASSWORD && dto.ruleValue() != null) {
            rule.setRuleValue(passwordEncoder.encode(dto.ruleValue()));
        }

        UrlAccessRuleModel saved = repository.save(rule);

        return Result.success(saved, 200);
    }

}

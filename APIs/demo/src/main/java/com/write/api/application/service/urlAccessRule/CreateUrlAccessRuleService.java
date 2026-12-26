package com.write.api.application.service.urlAccessRule;

import com.write.api.application.dto.outbox.CreateOutboxEventCommand;
import com.write.api.application.dto.outbox.events.urlAccessRule.UrlAccessRuleCreatedEvent;
import com.write.api.application.dto.urlAccessRule.CreateUrlAccessRuleDTO;
import com.write.api.application.mapper.urlAccessRule.CreateUrlAccessRuleMapper;
import com.write.api.application.shared.Result;
import com.write.api.application.shared.annotations.TrackExecutionTime;
import com.write.api.application.shared.annotations.UseService;
import com.write.api.core.domain.enums.AggregateTypeEnum;
import com.write.api.core.domain.enums.EventTypeEnum;
import com.write.api.core.domain.enums.TopicEnum;
import com.write.api.core.domain.enums.UrlAccessRuleTypeEnum;
import com.write.api.core.domain.exception.InternalServerErrorException;
import com.write.api.core.domain.model.UrlAccessRuleModel;
import com.write.api.core.domain.service.SnowflakeIdGenerator;
import com.write.api.ports.in.outbox.CreateOutboxEventUseCase;
import com.write.api.ports.in.urlAccessRule.CreateUrlAccessRuleUseCase;
import com.write.api.ports.out.repository.IUrlAccessRuleRepository;
import com.write.api.ports.out.repository.IUrlRepository;
import com.write.api.shared.db.DatabaseConstraintHandler;
import com.write.api.shared.tx.ResultTransaction;
import lombok.AccessLevel;
import org.springframework.security.crypto.password.PasswordEncoder;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.validation.annotation.Validated;


@Slf4j
@UseService
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class CreateUrlAccessRuleService implements CreateUrlAccessRuleUseCase {
    SnowflakeIdGenerator idGen;
    IUrlAccessRuleRepository repository;
    IUrlRepository urlRepository;
    CreateUrlAccessRuleMapper mapper;
    CreateOutboxEventUseCase outbox;
    PasswordEncoder passwordEncoder;

    @Override
    @ResultTransaction
    @TrackExecutionTime("url.access.create")
    public Result<UrlAccessRuleModel> execute(CreateUrlAccessRuleDTO dto, Long assignedByUserId) {
        int count = repository.countByUrlId(dto.urlId());

        if (count >= 50) {
            return Result.failure("Number max of rule is 50", 400);
        }

        String problem = UrlAccessRuleValidator.validate(dto.type(), dto.ruleValue(), dto.expiresAt()).orElse(null);
        if (problem != null) return Result.failure(problem, 400);

        boolean isBelong = urlRepository.existsByUserIdAndUrlId(assignedByUserId, dto.urlId());

        if (!isBelong) {
            return Result.failure(
                    "You do not have permission to manage this URL",
                    403
            );
        }

        UrlAccessRuleModel access = mapper.toDomain(dto);
        boolean isPassword = dto.type() == UrlAccessRuleTypeEnum.PASSWORD;
        access.setRuleValue(isPassword ? passwordEncoder.encode(dto.ruleValue()) : dto.ruleValue());
        access.setAssignedByUserId(assignedByUserId);
        access.setId(idGen.nextId());
        access.setActive(true);

        try {
            UrlAccessRuleModel inserted = repository.insert(access);

            var outboxResult = outbox.execute(
                    new CreateOutboxEventCommand(
                            AggregateTypeEnum.URL_ACCESS_RULE,
                            inserted.getId(),
                            EventTypeEnum.URL_ACCESS_RULE_CREATED,
                            TopicEnum.URL_ACCESS_RULE_CREATED,
                            UrlAccessRuleCreatedEvent.create(
                                    inserted.getId(),
                                    inserted.getUrlId(),
                                    inserted.getAssignedByUserId(),
                                    isPassword ? null : inserted.getRuleValue(),
                                    inserted.getType(),
                                    inserted.getCreatedAt()
                            )
                    )
            );

            if (outboxResult.isFailure()) return Result.failure(outboxResult.getErrors(), outboxResult.getStatusCode());

            return Result.success(inserted, 201);
        } catch (DataIntegrityViolationException e) {
            String message = e.getMostSpecificCause().getMessage();

            if (message == null) {
                return DatabaseConstraintHandler.handle(e);
            }

            String normalized = message.toLowerCase();

            if (normalized.contains("uk_url_access_rule")) {
                return Result.failure(
                        "Access rule already present for this url",
                        409
                );
            }

            if (normalized.contains("fk_url_access_rule_url_id")) {
                return Result.failure(
                        "Url not found",
                        404
                );
            }

            if (normalized.contains("fk_url_access_rule_user_id")) {
                return Result.failure(
                        "Assigned user not found",
                        404
                );
            }

            return DatabaseConstraintHandler.handle(e);
        } catch (Exception e) {
            log.error(
                    "Error creating access rule",
                    e
            );

            throw new InternalServerErrorException(
                    e.getMessage()
            );
        }

    }
}

package com.write.api.application.service.urlRedirectRule;

import com.write.api.ports.in.permission.CheckUrlPermissionUseCase;
import com.write.api.application.dto.outbox.CreateOutboxEventCommand;
import com.write.api.application.dto.outbox.events.urlRedirectRule.UrlRedirectRuleCreatedEvent;
import com.write.api.application.dto.urlRedirectRule.CreateUrlRedirectRuleDTO;
import com.write.api.application.mapper.urlRedirectRule.CreateUrlRedirectRuleServiceMapper;
import com.write.api.application.shared.Result;
import com.write.api.application.shared.annotations.TrackExecutionTime;
import com.write.api.application.shared.annotations.UseService;
import com.write.api.core.domain.enums.AggregateTypeEnum;
import com.write.api.core.domain.enums.EventTypeEnum;
import com.write.api.core.domain.enums.TopicEnum;
import com.write.api.core.domain.exception.InternalServerErrorException;
import com.write.api.core.domain.model.UrlRedirectRuleModel;
import com.write.api.core.domain.service.SnowflakeIdGenerator;
import com.write.api.ports.in.outbox.CreateOutboxEventUseCase;
import com.write.api.ports.in.urlRedirectRule.CreateUrlRedirectRuleUseCase;
import com.write.api.ports.out.repository.IUrlRedirectRuleRepository;
import com.write.api.shared.db.DatabaseConstraintHandler;
import com.write.api.shared.tx.ResultTransaction;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.dao.DataIntegrityViolationException;

@UseService
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class CreateUrlRedirectRuleService implements CreateUrlRedirectRuleUseCase {
    IUrlRedirectRuleRepository repository;
    CreateUrlRedirectRuleServiceMapper mapper;
    SnowflakeIdGenerator idGen;
    CreateOutboxEventUseCase outbox;
    CheckUrlPermissionUseCase urlPermission;

    @Override
    @ResultTransaction
    @TrackExecutionTime("url.redirect.create")
    public Result<UrlRedirectRuleModel> execute(CreateUrlRedirectRuleDTO dto, Long userId) {
        Result<Void> permission = urlPermission.execute(dto.urlId(), userId);
        if (permission.isFailure()) return Result.failure(permission.getErrors(), permission.getStatusCode());

        int count = repository.countByUrlId(dto.urlId());

        if (count >= 50) {
            return Result.failure("Number max of rule is 50", 400);
        }

        UrlRedirectRuleModel rule = mapper.toModel(dto);
        rule.setId(idGen.nextId());

        try {
            String hash = this.buildRuleHash(rule);
            rule.setRuleHash(hash);

            UrlRedirectRuleModel inserted = repository.insert(rule);

            var outboxResult = outbox.execute(
                    new CreateOutboxEventCommand(
                            AggregateTypeEnum.URL_REDIRECT_RULE,
                            inserted.getId(),
                            EventTypeEnum.URL_REDIRECT_RULE_CREATED,
                            TopicEnum.URL_REDIRECT_RULE_CREATED,
                            UrlRedirectRuleCreatedEvent.create(
                                    inserted.getId(),
                                    inserted.getUrlId(),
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

            if (message.contains("uk_rule_hash") || message.contains("uk_url_redirect_rules_hash")) {
                return  Result.failure(
                        "Rule already present in url",
                        409
                );
            }

            if (message.contains("fk_url_redirect_rules_url")) {
                return Result.failure(
                        "Url not found",
                        404
                );
            }

            return DatabaseConstraintHandler.handle(e);
        } catch (Exception e) {
            throw new InternalServerErrorException(
                    e.getMessage()
            );
        }
    }

    private String buildRuleHash(UrlRedirectRuleModel entity) {
        try {
            String raw = String.join("|",
                    String.valueOf(entity.getUrlId()),
                    String.valueOf(entity.getCountryCode()),
                    String.valueOf(entity.getRegion()),
                    String.valueOf(entity.getContinent()),
                    String.valueOf(entity.getOs()),
                    String.valueOf(entity.getBrowser()),
                    String.valueOf(entity.getMatchType()),
                    String.valueOf(entity.getRedirectUrl()),
                    String.valueOf(entity.getPriority())
            );

            java.security.MessageDigest digest = java.security.MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(raw.getBytes(java.nio.charset.StandardCharsets.UTF_8));

            StringBuilder hex = new StringBuilder();
            for (byte b : hash) {
                hex.append(String.format("%02x", b));
            }
            return hex.toString();
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IllegalStateException("Failed to build rule hash", e);
        }
    }
}

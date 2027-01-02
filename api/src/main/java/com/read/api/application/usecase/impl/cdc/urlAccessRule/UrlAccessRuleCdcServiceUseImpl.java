package com.read.api.application.usecase.impl.cdc.urlAccessRule;

import com.read.api.domain.exceptions.CdcProcessingException;
import java.time.Duration;
import com.read.api.application.usecase.base.UseCase;
import com.read.api.application.usecase.interfaces.cdc.urlAccessRule.UrlAccessRuleCdcServiceUse;
import com.read.api.application.usecase.interfaces.urlAccessRule.DeleteUrlAccessRuleByIdUseCase;
import com.read.api.application.usecase.interfaces.urlAccessRule.InsertUrlAccessRuleUseCase;
import com.read.api.application.usecase.interfaces.urlAccessRule.SaveUrlAccessRuleUseCase;
import com.read.api.domain.cdc.TiCdcEvent;
import com.read.api.domain.cdc.classes.UrlAccessRuleCdcEvent;
import com.read.api.domain.service.RedisCrudService;
import com.read.api.infrastructure.tx.ResultTransaction;
import com.read.api.utils.metrics.observed.ObservedMetric;
import io.github.resilience4j.retry.annotation.Retry;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@UseCase
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class UrlAccessRuleCdcServiceUseImpl implements UrlAccessRuleCdcServiceUse {

    private static final Duration DEDUPLICATION_TTL = Duration.ofDays(2);

    InsertUrlAccessRuleUseCase insert;
    SaveUrlAccessRuleUseCase save;
    DeleteUrlAccessRuleByIdUseCase delete;
    RedisCrudService redis;
    UrlAccessRuleCdcMapper mapper;

    @Override
    @ResultTransaction
    @Retry(name = "cdc-action")
    @ObservedMetric("url.access.rule.service.cdc")
    public void process(
            TiCdcEvent<UrlAccessRuleCdcEvent> event
    ) {

        String eventId = event.deduplicationKey();

        if (redis.exists(eventId)) {
            log.debug(
                    "Ignoring duplicated CDC event: {}",
                    eventId
            );

            return;
        }

        boolean success = false;

        try {

            if (event.isInsert()) {
                success = processInsert(event);
            } else if (event.isUpdate()) {
                success = processUpdate(event);
            } else if (event.isDelete()) {
                success = processDelete(event);
            }

            if (success) {
                redis.save(eventId, "processed", DEDUPLICATION_TTL);
            } else {
                throw new CdcProcessingException("CDC event was not applied: " + eventId);
            }

        } catch (Exception exception) {
            log.error("Error processing UrlAccessRule CDC event: {}", eventId, exception);

            throw exception;
        }
    }

    private boolean processInsert(
            TiCdcEvent<UrlAccessRuleCdcEvent> event
    ) {

        var rule = mapper.toModel(event.firstData());

        var result = insert.execute(rule);

        return result.isSuccess();
    }

    private boolean processUpdate(
            TiCdcEvent<UrlAccessRuleCdcEvent> event
    ) {

        var rule = mapper.toModel(event.firstData());

        var result = save.execute(rule);

        return result.isSuccess();
    }

    private boolean processDelete(
            TiCdcEvent<UrlAccessRuleCdcEvent> event
    ) {

        if (event.deletedRow() == null) return false;

        Long ruleId = event.deletedRow().id();

        var result = delete.execute(ruleId);

        return result.isSuccess() || result.getStatusCode() == 404;
    }
}

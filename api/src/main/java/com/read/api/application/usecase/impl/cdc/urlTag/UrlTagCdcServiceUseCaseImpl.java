package com.read.api.application.usecase.impl.cdc.urlTag;

import com.read.api.domain.exceptions.CdcProcessingException;
import java.time.Duration;
import com.read.api.application.usecase.base.UseCase;
import com.read.api.application.usecase.interfaces.cdc.urlTag.UrlTagCdcServiceUseCase;
import com.read.api.application.usecase.interfaces.urlTag.DeleteUrlTagByIdUseCase;
import com.read.api.application.usecase.interfaces.urlTag.InsertUrlTagUseCase;
import com.read.api.application.usecase.interfaces.urlTag.SaveUrlTagUseCase;
import com.read.api.domain.cdc.TiCdcEvent;
import com.read.api.domain.cdc.classes.UrlTagCdcEvent;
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
public class UrlTagCdcServiceUseCaseImpl implements UrlTagCdcServiceUseCase {

    private static final Duration DEDUPLICATION_TTL = Duration.ofDays(2);

    InsertUrlTagUseCase insert;
    SaveUrlTagUseCase save;
    DeleteUrlTagByIdUseCase delete;
    RedisCrudService redis;
    UrlTagCdcMapper mapper;

    @Override
    @ResultTransaction
    @Retry(name = "cdc-action")
    @ObservedMetric("url.tag.service.cdc")
    public void process(
            TiCdcEvent<UrlTagCdcEvent> event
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

            log.error(
                    "Error processing UrlTag CDC event: {}",
                    eventId,
                    exception
            );


            throw exception;

        }
    }

    private boolean processInsert(
            TiCdcEvent<UrlTagCdcEvent> event
    ) {

        var tag =
                mapper.toModel(
                        event.firstData()
                );

        var result =
                insert.execute(tag);

        return result.isSuccess();
    }

    private boolean processUpdate(
            TiCdcEvent<UrlTagCdcEvent> event
    ) {

        var tag =
                mapper.toModel(
                        event.firstData()
                );

        var result =
                save.execute(tag);

        return result.isSuccess();
    }

    private boolean processDelete(
            TiCdcEvent<UrlTagCdcEvent> event
    ) {

        if (event.deletedRow() == null) {

            return false;
        }

        Long tagId =
                event.deletedRow().id();

        var result =
                delete.execute(tagId);

        return result.isSuccess() || result.getStatusCode() == 404;
    }
}

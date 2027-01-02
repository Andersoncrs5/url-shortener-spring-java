package com.read.api.application.usecase.impl.cdc.user;

import com.read.api.domain.exceptions.CdcProcessingException;
import java.time.Duration;
import com.read.api.application.usecase.base.UseCase;
import com.read.api.application.usecase.interfaces.cdc.user.UserCdcServiceUseCase;
import com.read.api.application.usecase.interfaces.user.DeleteByIdUserUseCase;
import com.read.api.application.usecase.interfaces.user.InsertUserUseCase;
import com.read.api.application.usecase.interfaces.user.SaveUserUseCase;
import com.read.api.domain.cdc.TiCdcEvent;
import com.read.api.domain.cdc.classes.UserCdcEvent;
import com.read.api.domain.model.UserModel;
import com.read.api.domain.service.RedisCrudService;
import com.read.api.infrastructure.tx.ResultTransaction;
import com.read.api.utils.metrics.observed.ObservedMetric;
import com.read.api.utils.result.Result;
import io.github.resilience4j.retry.annotation.Retry;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@UseCase
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class UserCdcServiceUseCaseImpl implements UserCdcServiceUseCase {

    private static final Duration DEDUPLICATION_TTL = Duration.ofDays(2);

    InsertUserUseCase insert;
    SaveUserUseCase save;
    DeleteByIdUserUseCase delete;
    RedisCrudService redis;
    UserCdcMapper mapper;

    @Override
    @ResultTransaction
    @Retry(name = "cdc-action")
    @ObservedMetric("user.service.cdc")
    public void process(
            TiCdcEvent<UserCdcEvent> event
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
            log.error("Error processing CDC event: {}", eventId, exception);

            throw exception;
        }
    }

    private boolean processInsert(
            TiCdcEvent<UserCdcEvent> event
    ) {
        UserModel user =
                mapper.toModel(
                        event.firstData()
                );

        Result<UserModel> result =
                insert.execute(user);

        if (result.isFailure()) {

            log.error(
                    "Error inserting user: {}",
                    user.getEmail()
            );

            return false;
        }

        log.info(
                "User inserted: {}",
                user.getEmail()
        );

        return true;
    }

    private boolean processUpdate(
            TiCdcEvent<UserCdcEvent> event
    ) {
        UserModel user =
                mapper.toModel(
                        event.firstData()
                );

        Result<UserModel> result =
                save.execute(user);

        if (result.isFailure()) {

            log.error(
                    "Error updating user: {}",
                    user.getEmail()
            );

            return false;
        }

        log.info(
                "User updated: {}",
                user.getEmail()
        );

        return true;
    }

    private boolean processDelete(
            TiCdcEvent<UserCdcEvent> event
    ) {

        if (event.deletedRow() == null) {

            log.error(
                    "Delete event without old data"
            );

            return false;
        }

        Long userId =
                event.deletedRow().id();

        Result<Void> result =
                delete.execute(userId);

        if (result.isFailure() && result.getStatusCode() != 404) {

            log.error(
                    "Error deleting user: {}",
                    userId
            );

            return false;
        }

        log.info(
                "User deleted: {}",
                userId
        );

        return true;
    }
}
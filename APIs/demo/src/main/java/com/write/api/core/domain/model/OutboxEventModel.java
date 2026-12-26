package com.write.api.core.domain.model;

import com.write.api.core.domain.enums.AggregateTypeEnum;
import com.write.api.core.domain.enums.EventTypeEnum;
import com.write.api.core.domain.enums.OutboxStatusEnum;
import com.write.api.core.domain.enums.TopicEnum;
import com.write.api.core.domain.model.shared.BaseModel;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.FieldDefaults;

import java.time.LocalDateTime;

@Getter
@Setter
@FieldDefaults(level = AccessLevel.PRIVATE)
public class OutboxEventModel extends BaseModel {
    public static final int MAX_ATTEMPTS = 10;
    private static final long BASE_DELAY_SECONDS = 30;
    private static final long MAX_DELAY_SECONDS = 3600;


    AggregateTypeEnum aggregateType;

    Long aggregateId;

    EventTypeEnum eventType;

    String payload;

    TopicEnum topic;

    OutboxStatusEnum status;

    Integer retryCount;

    String errorMessage;

    LocalDateTime nextRetryAt;

    LocalDateTime processedAt;

    public void markPublished(LocalDateTime now) {
        status = OutboxStatusEnum.PROCESSED;
        processedAt = now;
        nextRetryAt = null;
        errorMessage = null;
    }

    /** Reagenda com espera de 30s, 60s, 120s... até 1h; sem tentativas, vira FAILED e o job avisa os admins. */
    public void registerFailure(String message, LocalDateTime now) {
        int attempts = retryCount == null ? 1 : retryCount + 1;
        retryCount = attempts;
        errorMessage = message;

        if (attempts >= MAX_ATTEMPTS) {
            status = OutboxStatusEnum.FAILED;
            nextRetryAt = null;
            return;
        }

        status = OutboxStatusEnum.RETRYING;
        nextRetryAt = now.plusSeconds(Math.min(BASE_DELAY_SECONDS << (attempts - 1), MAX_DELAY_SECONDS));
    }
}

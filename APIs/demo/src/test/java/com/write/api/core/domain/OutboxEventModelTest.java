package com.write.api.core.domain;

import com.write.api.core.domain.enums.OutboxStatusEnum;
import com.write.api.core.domain.model.OutboxEventModel;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

class OutboxEventModelTest {

    private final LocalDateTime now = LocalDateTime.of(2026, 1, 1, 12, 0);
    private OutboxEventModel event;

    @BeforeEach
    void setup() {
        event = new OutboxEventModel();
        event.setStatus(OutboxStatusEnum.PENDING);
        event.setRetryCount(0);
    }

    @Test
    void shouldScheduleRetryWithExponentialBackoff() {
        event.registerFailure("down", now);
        assertThat(event.getStatus()).isEqualTo(OutboxStatusEnum.RETRYING);
        assertThat(event.getNextRetryAt()).isEqualTo(now.plusSeconds(30));

        event.registerFailure("down", now);
        assertThat(event.getRetryCount()).isEqualTo(2);
        assertThat(event.getNextRetryAt()).isEqualTo(now.plusSeconds(60));
    }

    @Test
    void shouldCapBackoffAtOneHour() {
        event.setRetryCount(8);
        event.registerFailure("down", now);
        assertThat(event.getNextRetryAt()).isEqualTo(now.plusHours(1));
    }

    @Test
    void shouldFailForGoodWhenAttemptsRunOut() {
        event.setRetryCount(OutboxEventModel.MAX_ATTEMPTS - 1);
        event.registerFailure("down", now);
        assertThat(event.getStatus()).isEqualTo(OutboxStatusEnum.FAILED);
        assertThat(event.getNextRetryAt()).isNull();
    }

    @Test
    void shouldClearErrorWhenPublished() {
        event.registerFailure("down", now);
        event.markPublished(now);
        assertThat(event.getStatus()).isEqualTo(OutboxStatusEnum.PROCESSED);
        assertThat(event.getErrorMessage()).isNull();
        assertThat(event.getNextRetryAt()).isNull();
        assertThat(event.getProcessedAt()).isEqualTo(now);
    }
}

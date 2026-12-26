package com.read.api.support;

import com.read.api.api.base.BaseIntegrationTest;
import io.github.resilience4j.ratelimiter.RateLimiter;
import io.github.resilience4j.ratelimiter.RateLimiterRegistry;
import io.micrometer.core.instrument.MeterRegistry;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Anotação sem o aspecto ligado não dá erro: só deixa de fazer efeito. */
class AspectsTest extends BaseIntegrationTest {

    @Autowired MeterRegistry meters;
    @Autowired RateLimiterRegistry limiters;

    @Test
    void shouldMeasureUseCase() throws Exception {
        mockMvc.perform(get("/naoexiste")).andExpect(status().isNotFound());

        assertThat(meters.find("url.resolve.calls").counter()).isNotNull();
        assertThat(meters.find("url.resolve.duration").tag("outcome", "rejected").timer()).isNotNull();
    }

    @Test
    void shouldRefuseAboveTheLimit() throws Exception {
        RateLimiter limiter = limiters.rateLimiter("redirect");
        limiter.drainPermissions();
        limiter.changeLimitForPeriod(1);
        try {
            int refused = 0;
            for (int i = 0; i < 20; i++) {
                if (mockMvc.perform(get("/naoexiste")).andReturn().getResponse().getStatus() == 429) refused++;
            }
            assertThat(refused).isPositive();
        } finally {
            limiter.changeLimitForPeriod(2000);
            // O período em curso segue esgotado e afetaria o próximo teste.
            await().until(() -> limiter.getMetrics().getAvailablePermissions() > 1);
        }
    }
}

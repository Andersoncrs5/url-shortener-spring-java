package com.read.api.cdc;

import com.read.api.cdc.base.BaseCdcTest;
import com.read.api.domain.enums.DeadLetterStatus;
import com.read.api.domain.event.UrlClickedEvent;
import com.read.api.domain.enums.BrowserEnum;
import com.read.api.domain.enums.DeviceTypeEnum;
import com.read.api.domain.model.DeadLetterEventModel;
import com.read.api.domain.model.UrlAccessRuleModel;
import com.read.api.domain.model.UrlModel;
import com.read.api.domain.repository.UrlAccessRuleRepository;
import com.read.api.domain.repository.UrlRepository;
import com.read.api.infrastructure.job.DeadLetterRetryJob;
import com.read.api.infrastructure.persistence.entity.DeadLetterEventEntity;
import com.read.api.infrastructure.persistence.entity.UrlEntity;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

/**
 * Uses the payload in the format of TiCDC (canal-json): snake_case columns and every value as text.
 */
public class UrlCdcFlowTest extends BaseCdcTest {

    @Autowired private UrlRepository urlRepository;
    @Autowired private UrlAccessRuleRepository ruleRepository;
    @Autowired private DeadLetterRetryJob retryJob;

    @Test
    void shouldReplicateInsertUpdateAndDelete() {
        Long id = generator.nextId();
        String code = "c" + id % 1_000_000_000;

        send("urls", "INSERT", 1, url(id, code, "Title", "2026-01-01 10:00:00"));

        UrlModel inserted = await().atMost(Duration.ofSeconds(20))
                .until(() -> urlRepository.findByShortCode(code).orElse(null), url -> url != null);
        assertThat(inserted.getId()).isEqualTo(id);
        assertThat(inserted.getUserId()).isEqualTo(9L);
        assertThat(inserted.getOriginalUrl()).isEqualTo("https://example.com/page");
        assertThat(inserted.isCustomAlias()).isTrue();
        assertThat(inserted.getCreatedAt()).isEqualTo(LocalDateTime.of(2026, 1, 1, 10, 0));

        // An update of the url can not erase what only exists in the read database
        urlRepository.addTag(id, "java");
        urlRepository.registerClick(new UrlClickedEvent(
                UUID.randomUUID().toString(), id, Instant.now(), "BR", null,
                DeviceTypeEnum.DESKTOP, null, BrowserEnum.CHROME, null, null, false
        ));

        send("urls", "UPDATE", 2, url(id, code, "New title", "2026-01-01 11:00:00"));

        await().atMost(Duration.ofSeconds(20)).untilAsserted(() ->
                assertThat(urlRepository.findById(id).orElseThrow().getTitle()).isEqualTo("New title"));

        UrlModel updated = urlRepository.findById(id).orElseThrow();
        assertThat(updated.getTags()).containsExactly("java");
        assertThat(updated.getMetric().getTagCount()).isEqualTo(1);
        assertThat(updated.getMetric().getRedirects()).isEqualTo(1);
        assertThat(updated.getMetric().getBrowsers()).containsEntry(BrowserEnum.CHROME, 1L);
        assertThat(updated.getLastAccessAt()).isNotNull();

        send("urls", "DELETE", 3, url(id, code, "New title", "2026-01-01 11:00:00"));

        await().atMost(Duration.ofSeconds(20)).until(() -> !urlRepository.existsById(id));
    }

    @Test
    void shouldNotDiscardRowsOfTheSameTransaction() {
        Long first = generator.nextId();
        Long second = generator.nextId();

        send("urls", "INSERT", 50, url(first, "a" + first % 1_000_000_000, "A", "2026-01-01 10:00:00"));
        send("urls", "INSERT", 50, url(second, "b" + second % 1_000_000_000, "B", "2026-01-01 10:00:00"));

        await().atMost(Duration.ofSeconds(20))
                .until(() -> urlRepository.existsById(first) && urlRepository.existsById(second));
    }

    @Test
    void shouldRecoverFromTheDlqARuleThatArrivedBeforeItsUrl() {
        Long urlId = generator.nextId();
        Long ruleId = generator.nextId();

        send("url_access_rule", "INSERT", 1, """
                {"id":"%d","url_id":"%d","type":"REQUIRE_AUTH","rule_value":"true","active":"1","assigned_by_user_id":"9",
                 "expires_at":"2099-01-01 00:00:00","created_at":"2026-01-01 10:00:00","updated_at":"2026-01-01 10:00:00"}
                """.formatted(ruleId, urlId));

        Query query = Query.query(Criteria.where("eventType").is("urlAccessRule").and("payload").regex(ruleId.toString()));

        await().atMost(Duration.ofSeconds(30)).until(() -> template.exists(query, DeadLetterEventEntity.class));

        send("urls", "INSERT", 2, url(urlId, "d" + urlId % 1_000_000_000, "Title", "2026-01-01 10:00:00"));
        await().atMost(Duration.ofSeconds(20)).until(() -> urlRepository.existsById(urlId));

        // The scheduled job can have already tried it, so the next date is anticipated
        await().atMost(Duration.ofSeconds(40)).until(() -> {
            template.updateFirst(
                    query,
                    new org.springframework.data.mongodb.core.query.Update().set("nextRetryAt", LocalDateTime.now().minusMinutes(1)),
                    DeadLetterEventEntity.class
            );
            retryJob.execute();

            return ruleRepository.existsById(ruleId);
        });

        UrlAccessRuleModel rule = ruleRepository.findById(ruleId).orElseThrow();
        assertThat(rule.getUrlId()).isEqualTo(urlId);
        assertThat(rule.getExpiresAt()).isEqualTo(LocalDateTime.of(2099, 1, 1, 0, 0));

        await().atMost(Duration.ofSeconds(10)).until(() ->
                template.findOne(query, DeadLetterEventEntity.class).getStatus() == DeadLetterStatus.PROCESSED);
    }

    @Test
    void shouldHaveTheIndexes() {
        assertThat(template.indexOps(UrlEntity.class).getIndexInfo())
                .anyMatch(index -> index.isUnique() && index.isIndexForFields(java.util.List.of("shortCode")));
    }

    private void send(String table, String type, long ts, String row) {
        kafkaTemplate.send(table, """
                {"id":0,"database":"url_shortener","table":"%s","pkNames":["id"],"isDdl":false,"type":"%s",
                 "es":1767261600000,"ts":%d,"sql":"","sqlType":{},"mysqlType":{},"data":[%s],"old":null}
                """.formatted(table, type, ts, row)).join();
    }

    private String url(Long id, String code, String title, String updatedAt) {
        return """
                {"id":"%d","version":"1","user_id":"9","short_code":"%s","description":null,"favicon_url":null,
                 "original_url":"https://example.com/page","title":"%s","domain":null,"status":"ACTIVE",
                 "access_type":"PUBLIC","password_hash":null,"custom_alias":"1","deleted_at":null,"expires_at":null,
                 "last_access_at":null,"created_at":"2026-01-01 10:00:00","updated_at":"%s"}
                """.formatted(id, code, title, updatedAt);
    }
}

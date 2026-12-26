package com.read.api.cdc;

import com.read.api.cdc.base.BaseCdcTest;
import com.read.api.application.replication.ReplicateChangeUseCase;
import com.read.api.application.usecase.interfaces.deadLetterEvent.RetryDeadLetterEventUseCase;
import com.read.api.domain.enums.DeadLetterStatus;
import com.read.api.domain.model.DeadLetterEventModel;
import com.read.api.domain.repository.DeadLetterEventRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.bson.Document;
import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

/** Mensagens no formato canal-json, como o TiCDC as publica: colunas em snake_case e valores em texto. */
class CdcReplicationTest extends BaseCdcTest {

    @Autowired ReplicateChangeUseCase replicate;
    @Autowired RetryDeadLetterEventUseCase retry;
    @Autowired DeadLetterEventRepository letters;

    @Test
    void shouldReplicateUrlInsertAndUpdateKeepingWhatOnlyTheReadSideKnows() {
        long id = generator.nextId();
        kafkaTemplate.send("urls", message("urls", "INSERT", url(id, "Antes")));
        await().atMost(Duration.ofSeconds(20)).untilAsserted(() -> assertThat(find("urls", id))
                .isNotNull().containsEntry("shortCode", "c" + id).containsEntry("title", "Antes"));

        template.getCollection("urls").updateOne(new Document("_id", id),
                Document.parse("{$addToSet:{tags:'java'},$inc:{'metric.redirects':7}}"));
        kafkaTemplate.send("urls", message("urls", "UPDATE", url(id, "Depois")));

        await().atMost(Duration.ofSeconds(20)).untilAsserted(() -> {
            Document found = find("urls", id);
            assertThat(found).containsEntry("title", "Depois");
            assertThat(found.getList("tags", String.class)).containsExactly("java");
            assertThat(found.get("metric", Document.class).get("redirects")).asString().isEqualTo("7");
        });
    }

    @Test
    void shouldDeleteWhenTheRowComesInData() {
        long id = generator.nextId();
        kafkaTemplate.send("urls", message("urls", "INSERT", url(id, "x")));
        await().atMost(Duration.ofSeconds(20)).until(() -> find("urls", id) != null);

        kafkaTemplate.send("urls", message("urls", "DELETE", url(id, "x")));
        await().atMost(Duration.ofSeconds(20)).until(() -> find("urls", id) == null);
    }

    @Test
    void shouldReplicateEveryRowOfTheSameCommit() {
        long first = generator.nextId();
        long second = generator.nextId();
        kafkaTemplate.send("urls", message("urls", "INSERT", url(first, "1")));
        kafkaTemplate.send("urls", message("urls", "INSERT", url(second, "2")));

        await().atMost(Duration.ofSeconds(20)).until(() -> find("urls", first) != null && find("urls", second) != null);
    }

    @Test
    void shouldLinkAndUnlinkRoles() {
        long user = generator.nextId();
        long role = generator.nextId();
        long link = generator.nextId();
        String linkRow = "{\"id\":\"%d\",\"user_id\":\"%d\",\"role_id\":\"%d\"}".formatted(link, user, role);
        kafkaTemplate.send("roles", message("roles", "INSERT", "{\"id\":\"%d\",\"name\":\"R%d\",\"active\":\"1\"}".formatted(role, role)));
        await().atMost(Duration.ofSeconds(20)).until(() -> find("roles", role) != null);

        kafkaTemplate.send("user_roles", message("user_roles", "INSERT", linkRow));
        kafkaTemplate.send("users", message("users", "INSERT",
                "{\"id\":\"%d\",\"version\":\"0\",\"name\":\"Ana\",\"email\":\"a%d@x.com\",\"active\":\"1\",\"blocked_at\":null}".formatted(user, user)));

        await().atMost(Duration.ofSeconds(20)).untilAsserted(() -> {
            Document found = find("users", user);
            assertThat(found).isNotNull().containsEntry("name", "Ana").containsEntry("active", true);
            assertThat(found.getList("roles", String.class)).containsExactly("R" + role);
        });

        kafkaTemplate.send("user_roles", message("user_roles", "DELETE", linkRow));
        await().atMost(Duration.ofSeconds(20)).untilAsserted(() ->
                assertThat(find("users", user).getList("roles", String.class)).isEmpty());
    }

    @Test
    void shouldReadEnumColumnsByPosition() {
        long id = generator.nextId();
        kafkaTemplate.send("url_redirect_rules", message("url_redirect_rules", "INSERT", """
                {"id":"%d","url_id":"%d","country_code":null,"region":null,"continent":null,"os":"5","browser":"1",\
                "match_type":"1","redirect_url":"https://a.com","priority":"3","active":"1","start_at":null,"end_at":null,\
                "rule_hash":"h","created_at":"2026-12-26 10:00:00","updated_at":"2026-12-26 10:00:00"}""".formatted(id, id)));

        await().atMost(Duration.ofSeconds(20)).untilAsserted(() -> assertThat(find("UrlRedirectRules", id)).isNotNull()
                .containsEntry("os", "IOS").containsEntry("browser", "CHROME").containsEntry("matchType", "EXACT"));
    }

    @Test
    void shouldStoreWhatCouldNotBeAppliedAsDeadLetter() {
        long id = generator.nextId();
        String row = "{\"id\":\"%d\",\"url_id\":\"%d\",\"tag_id\":\"%d\"}".formatted(id, id, id);
        kafkaTemplate.send("url_tag_links", message("url_tag_links", "INSERT", row));

        await().atMost(Duration.ofSeconds(40)).untilAsserted(() -> assertThat(template.getCollection("dead_letter_events")
                .find(new Document("sourceTopic", "url_tag_links")).into(new java.util.ArrayList<>()))
                .anySatisfy(d -> {
                    assertThat(d.getString("payload")).contains(String.valueOf(id));
                    assertThat(d).containsEntry("status", "PENDING").containsKey("nextRetryAt");
                }));
    }

    @Test
    void shouldIgnoreSchemaChanges() {
        String ddl = """
                {"id":0,"database":"url_shortener","table":"urls","pkNames":null,"isDdl":true,"type":"%s","es":1,"ts":1,"sql":"...","data":null,"old":null}""";
        for (String type : java.util.List.of("CREATE", "CINDEX", "ALTER", "ERASE")) {
            assertThat(replicate.execute(ddl.formatted(type))).isEmpty();
        }
    }

    @Test
    void shouldIgnoreChangeOlderThanTheStoredOne() {
        long id = generator.nextId();
        long now = System.currentTimeMillis();
        replicate.execute(message("urls", "UPDATE", url(id, "nova"), now));
        replicate.execute(message("urls", "UPDATE", url(id, "velha"), now - 1));
        assertThat(find("urls", id)).containsEntry("title", "nova");

        replicate.execute(message("urls", "UPDATE", url(id, "nova"), now));
        assertThat(find("urls", id)).containsEntry("title", "nova");
    }

    @Test
    void shouldFollowRenameAndRemovalOfTagAndRole() {
        long tag = generator.nextId();
        long url = generator.nextId();
        long role = generator.nextId();
        long user = generator.nextId();
        String tagRow = "{\"id\":\"%d\",\"user_id\":\"5\",\"name\":\"%s\"}";
        replicate.execute(message("url_tags", "INSERT", tagRow.formatted(tag, "a" + tag)));
        replicate.execute(message("urls", "INSERT", url(url, "x")));
        replicate.execute(message("url_tag_links", "INSERT", "{\"id\":\"1\",\"url_id\":\"%d\",\"tag_id\":\"%d\"}".formatted(url, tag)));
        replicate.execute(message("url_tags", "UPDATE", tagRow.formatted(tag, "b" + tag)));
        assertThat(find("urls", url).getList("tags", String.class)).containsExactly("b" + tag);
        replicate.execute(message("url_tags", "DELETE", tagRow.formatted(tag, "b" + tag)));
        assertThat(find("urls", url).getList("tags", String.class)).isEmpty();

        String roleRow = "{\"id\":\"%d\",\"name\":\"R%d\"}".formatted(role, role);
        replicate.execute(message("roles", "INSERT", roleRow));
        replicate.execute(message("user_roles", "INSERT", "{\"id\":\"1\",\"user_id\":\"%d\",\"role_id\":\"%d\"}".formatted(user, role)));
        replicate.execute(message("roles", "DELETE", roleRow));
        assertThat(find("users", user).getList("roles", String.class)).isEmpty();
    }

    @Test
    void shouldApplyDeadLetterOnRetry() {
        long id = generator.nextId();
        DeadLetterEventModel letter = letters.insert(DeadLetterEventModel.create(id, "urls", "urls.dlq", "urls", message("urls", "INSERT", url(id, "x")), 3));
        assertThat(retry.execute(letter.getId()).isSuccess()).isTrue();
        assertThat(find("urls", id)).isNotNull();
        assertThat(retry.execute(letter.getId()).getStatusCode()).isEqualTo(409);

        DeadLetterEventModel broken = letters.insert(DeadLetterEventModel.create(id + 1, "urls", "urls.dlq", "urls", "{", 1));
        assertThat(retry.execute(broken.getId()).getStatusCode()).isEqualTo(422);
        assertThat(letters.findById(broken.getId()).orElseThrow().getStatus()).isEqualTo(DeadLetterStatus.FAILED);
    }

    private Document find(String collection, long id) {
        return template.getCollection(collection).find(new Document("_id", id)).first();
    }

    private static String url(long id, String title) {
        return """
                {"id":"%d","version":"0","user_id":"5","short_code":"c%d","original_url":"https://example.com",\
                "title":"%s","description":null,"favicon_url":null,"domain":"example.com","status":"ACTIVE",\
                "access_type":"PUBLIC","password_hash":null,"custom_alias":"0","deleted_at":null,"expires_at":null,\
                "last_access_at":null,"created_at":"2026-12-26 10:00:00","updated_at":"2026-12-26 10:00:00"}""".formatted(id, id, title);
    }

    private static String message(String table, String type, String row) {
        return message(table, type, row, System.currentTimeMillis());
    }

    private static String message(String table, String type, String row, long committedAt) {
        return """
                {"id":0,"database":"url_shortener","table":"%s","pkNames":["id"],"isDdl":false,"type":"%s",\
                "es":%d,"ts":%d,"sql":"","sqlType":{"id":-5},"mysqlType":{"id":"bigint"},"old":null,"data":[%s]}"""
                .formatted(table, type, committedAt, committedAt, row);
    }
}

package com.notify.notify;

import com.notify.notify.domain.model.Notification;
import com.notify.notify.domain.model.NotificationStatus;
import com.notify.notify.domain.model.User;
import com.notify.notify.domain.repository.NotificationRepository;
import com.notify.notify.domain.repository.UserRepository;
import io.micrometer.core.instrument.MeterRegistry;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** O serviço inteiro com Kafka, MySQL e servidor de e-mail reais. */
@ActiveProfiles("test")
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class NotifyIntegrationTest {

    @Autowired KafkaTemplate<Object, Object> kafka;
    @Autowired UserRepository users;
    @Autowired NotificationRepository notifications;
    @Autowired JdbcTemplate jdbc;
    @Autowired JsonMapper mapper;
    @Autowired MeterRegistry registry;
    @Autowired MockMvc mvc;
    @Value("${test.mailpit.url}") String mailpit;

    @BeforeEach
    void setUp() {
        RestClient.create(mailpit).delete().uri("/api/v1/messages").retrieve().toBodilessEntity();
        for (String table : List.of("users", "roles", "user_roles")) jdbc.update("DELETE FROM " + table);
    }

    @Test
    void shouldSendWelcomeEmailOnceAndEscapeTheName() {
        String event = UUID.randomUUID().toString();
        String message = welcome(event, "ana@example.com", "Ana <script>alert(1)</script> $1");
        kafka.send("notify", message);
        kafka.send("notify", message);
        kafka.send("notify", welcome(UUID.randomUUID().toString(), "fim@example.com", "Fim"));

        await().untilAsserted(() -> assertThat(inbox("fim@example.com")).hasSize(1));
        assertThat(inbox("ana@example.com")).hasSize(1);

        String html = body(inbox("ana@example.com").getFirst());
        assertThat(html).contains("Ana &lt;script&gt;alert(1)&lt;/script&gt; $1").doesNotContain("<script>", "{{");
        assertThat(notifications.findByEventId(event)).get()
                .returns(NotificationStatus.SENT, Notification::getStatus)
                .returns(1, Notification::getAttempts);
        assertThat(registry.get("notifications.emails").tag("outcome", "sent").counter().count()).isGreaterThanOrEqualTo(2);
    }

    @Test
    void shouldIgnoreOtherEventsAndKeepWorking() {
        kafka.send("notify", "{\"eventId\":\"1\",\"eventType\":\"FAREWELL\",\"payload\":\"{}\"}");
        kafka.send("notify", welcome(UUID.randomUUID().toString(), "depois@example.com", "Depois"));
        await().untilAsserted(() -> assertThat(inbox("depois@example.com")).hasSize(1));
    }

    @Test
    void shouldSendUnreadableMessageToDeadLetterWithoutStoppingTheQueue() {
        double before = deadLetters("notify");
        kafka.send("notify", "not json");
        await().atMost(Duration.ofSeconds(40)).untilAsserted(() -> assertThat(deadLetters("notify")).isEqualTo(before + 1));

        kafka.send("notify", welcome(UUID.randomUUID().toString(), "viva@example.com", "Viva"));
        await().untilAsserted(() -> assertThat(inbox("viva@example.com")).hasSize(1));
    }

    @Test
    void shouldReplicateUserWithRolesInAnyOrder() {
        kafka.send("user_roles", change("user_roles", "INSERT", 1, "{\"id\":\"1\",\"user_id\":\"7\",\"role_id\":\"3\"}"));
        kafka.send("roles", change("roles", "INSERT", 1, "{\"id\":\"3\",\"name\":\"ADMIN\",\"description\":null,\"active\":\"1\"}"));
        kafka.send("users", change("users", "INSERT", 1, user("Ana")));

        await().untilAsserted(() -> assertThat(users.findById(7L)).contains(
                new User(7L, "Ana", "ana@example.com", true, false, LocalDateTime.of(2026, 1, 2, 3, 4, 5), Set.of("ADMIN"))));

        kafka.send("roles", change("roles", "DELETE", 2, "{\"id\":\"3\",\"name\":\"ADMIN\"}"));
        await().untilAsserted(() -> assertThat(users.findById(7L).orElseThrow().roles()).isEmpty());

        kafka.send("users", change("users", "DELETE", 3, user("Ana")));
        await().untilAsserted(() -> assertThat(users.findById(7L)).isEmpty());
    }

    @Test
    void shouldIgnoreRepeatedAndOlderChange() {
        double before = deadLetters("users");
        kafka.send("users", "7", change("users", "CREATE", 1, "").replace("false", "true").replace("[]", "null"));
        kafka.send("users", "7", change("users", "INSERT", 10, user("Nova")));
        kafka.send("users", "7", change("users", "INSERT", 10, user("Nova")));
        kafka.send("users", "7", change("users", "UPDATE", 9, user("Velha")));
        kafka.send("users", "7", change("users", "UPDATE", 11, user("Final").replace("\"7\"", "\"8\"")));

        await().untilAsserted(() -> assertThat(users.findById(8L)).isPresent());
        assertThat(users.findById(7L).orElseThrow().name()).isEqualTo("Nova");
        assertThat(deadLetters("users")).isEqualTo(before);
    }

    @Test
    void shouldExposeOnlyHealthAndMetrics() throws Exception {
        mvc.perform(get("/actuator/health/readiness")).andExpect(status().isOk());
        mvc.perform(get("/actuator/prometheus")).andExpect(status().isOk());
        mvc.perform(get("/actuator/env")).andExpect(status().isForbidden());
        mvc.perform(get("/")).andExpect(status().isForbidden());
    }

    private double deadLetters(String topic) {
        var counter = registry.find("notifications.dead.letters").tag("topic", topic).counter();
        return counter == null ? 0 : counter.count();
    }

    private String welcome(String eventId, String email, String name) {
        String payload = mapper.writeValueAsString(Map.of("userId", 7, "email", email, "name", name));
        return mapper.writeValueAsString(Map.of("eventId", eventId, "aggregateType", "USER", "aggregateId", 7,
                "eventType", "WELCOME_EMAIL", "topic", "notify", "payload", payload, "version", 1));
    }

    private static String user(String name) {
        return """
                {"id":"7","name":"%s","email":"ana@example.com","active":"1","email_verified":"0","blocked_at":"2026-01-02 03:04:05"}""".formatted(name);
    }

    private static String change(String table, String type, long committedAt, String row) {
        return """
                {"id":0,"database":"url_shortener","table":"%s","pkNames":["id"],"isDdl":false,"type":"%s","es":%d,"ts":%d,"sql":"","data":[%s],"old":null}"""
                .formatted(table, type, committedAt, committedAt, row);
    }

    private List<String> inbox(String recipient) {
        JsonNode found = mapper.readTree(RestClient.create(mailpit).get()
                .uri("/api/v1/search?query={query}", "to:" + recipient).retrieve().body(String.class));
        return found.path("messages").valueStream().map(message -> message.path("ID").asString()).toList();
    }

    private String body(String id) {
        return mapper.readTree(RestClient.create(mailpit).get().uri("/api/v1/message/{id}", id).retrieve().body(String.class))
                .path("HTML").asString();
    }
}

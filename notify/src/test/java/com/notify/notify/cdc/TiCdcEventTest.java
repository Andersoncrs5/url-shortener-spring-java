package com.notify.notify.cdc;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.notify.notify.configs.jackson.JacksonConfig;
import com.notify.notify.globals.classes.cdc.TiCdcEvent;
import com.notify.notify.modules.user.dto.UserCdcEvent;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Payload in the format of TiCDC (canal-json): snake_case columns and every value as text.
 */
class TiCdcEventTest {

    private final ObjectMapper mapper = new JacksonConfig().objectMapper();

    @Test
    void shouldReadTheColumnsOfTheDatabase() throws Exception {
        TiCdcEvent<UserCdcEvent> event = read("INSERT", 10, "null");

        UserCdcEvent user = event.firstData();
        assertThat(user.passwordHash()).isEqualTo("hash");
        assertThat(user.emailVerified()).isTrue();
        assertThat(user.attemptsLoginFailed()).isEqualTo(2);
        assertThat(user.createdAt()).isEqualTo(LocalDateTime.of(2026, 1, 2, 3, 4, 5));
    }

    @Test
    void shouldFindTheDeletedRowInData() throws Exception {
        assertThat(read("DELETE", 10, "null").deletedRow().id()).isEqualTo(10L);
    }

    @Test
    void shouldNotShareTheKeyBetweenRowsOfTheSameTransaction() throws Exception {
        String old = "[{\"name\":\"only what changed\"}]";

        assertThat(read("UPDATE", 10, old).deduplicationKey())
                .isNotEqualTo(read("UPDATE", 11, old).deduplicationKey())
                .isEqualTo(read("UPDATE", 10, old).deduplicationKey());
    }

    private TiCdcEvent<UserCdcEvent> read(String type, long id, String old) throws Exception {
        return mapper.readValue("""
                {"id":0,"database":"url_shortener","table":"users","pkNames":["id"],"isDdl":false,"type":"%s",
                 "es":1,"ts":2,"sql":"","sqlType":{},"mysqlType":{},"old":%s,
                 "data":[{"id":"%d","version":"1","name":"Ana","email":"ana@test.com","password_hash":"hash","active":"1",
                          "email_verified":"1","attempts_login_failed":"2","blocked_at":null,"last_login_at":null,
                          "created_at":"2026-01-02 03:04:05","updated_at":"2026-01-02 03:04:05"}]}
                """.formatted(type, old, id), new TypeReference<>() {});
    }
}

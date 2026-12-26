package com.write.api.core.domain;

import com.write.api.core.domain.model.UserModel;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

class UserModelTest {

    private final LocalDateTime now = LocalDateTime.of(2026, 1, 1, 12, 0);

    @Test
    void shouldBlockOnlyOnThirdFailure() {
        UserModel user = new UserModel();
        user.registerFailedLogin(now);
        user.registerFailedLogin(now);
        assertThat(user.isBlocked(now)).isFalse();

        user.registerFailedLogin(now);
        assertThat(user.isBlocked(now)).isTrue();
        assertThat(user.isBlocked(now.plusHours(5))).isFalse();
    }

    @Test
    void shouldRestartCountAfterBlockExpires() {
        UserModel user = new UserModel();
        for (int i = 0; i < 3; i++) user.registerFailedLogin(now);

        user.registerFailedLogin(now.plusHours(5));

        assertThat(user.getAttemptsLoginFailed()).isEqualTo(1);
        assertThat(user.isBlocked(now.plusHours(5))).isFalse();
    }
}

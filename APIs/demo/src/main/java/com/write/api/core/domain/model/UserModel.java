package com.write.api.core.domain.model;

import com.write.api.core.domain.model.shared.BaseModel;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.FieldDefaults;

import java.time.LocalDateTime;

@Getter
@Setter
@FieldDefaults(level = AccessLevel.PRIVATE)
public class UserModel extends BaseModel {
    public static final int MAX_FAILED_LOGINS = 3;
    public static final int BLOCK_HOURS = 4;


    String name;
    String email;
    String refreshToken;
    String passwordHash;
    boolean active;
    boolean emailVerified;
    LocalDateTime lastLoginAt;
    LocalDateTime blockedAt;
    int attemptsLoginFailed = 0;

    public boolean isBlocked(LocalDateTime now) {
        return blockedAt != null && blockedAt.isAfter(now);
    }

    /** Soma uma falha; na terceira bloqueia. Bloqueio vencido recomeça a contagem. */
    public void registerFailedLogin(LocalDateTime now) {
        if (blockedAt != null && !isBlocked(now)) {
            blockedAt = null;
            attemptsLoginFailed = 0;
        }

        attemptsLoginFailed++;

        if (attemptsLoginFailed >= MAX_FAILED_LOGINS) {
            blockedAt = now.plusHours(BLOCK_HOURS);
        }
    }

    public void registerSuccessfulLogin(LocalDateTime now) {
        attemptsLoginFailed = 0;
        blockedAt = null;
        lastLoginAt = now;
    }

}
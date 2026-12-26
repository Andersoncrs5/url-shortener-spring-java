package com.read.api.domain.model;

import com.read.api.domain.enums.UrlAccessRuleTypeEnum;
import com.read.api.domain.model.base.BaseModel;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.FieldDefaults;

import java.time.LocalDateTime;

@Getter
@Setter
@FieldDefaults(level = AccessLevel.PRIVATE)
public class UrlAccessRuleModel extends BaseModel {
    Long urlId;

    UrlAccessRuleTypeEnum type;

    String ruleValue;

    boolean active;

    Long assignedByUserId;

    LocalDateTime expiresAt;

    /**
     * Fora de EXPIRES_AT, {@code expiresAt} é a validade da própria regra. Em EXPIRES_AT ele é o prazo do link,
     * então a regra continua valendo depois dele.
     */
    public boolean isInForce(LocalDateTime now) {
        return active && (type == UrlAccessRuleTypeEnum.EXPIRES_AT || expiresAt == null || now.isBefore(expiresAt));
    }

    /** Prazo do link em uma regra EXPIRES_AT. */
    public LocalDateTime deadline() {
        return expiresAt != null ? expiresAt : LocalDateTime.parse(ruleValue);
    }
}

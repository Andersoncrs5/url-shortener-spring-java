package com.read.api.domain.redirect;

import com.read.api.domain.enums.UrlAccessRuleTypeEnum;

/** Motivo da recusa. {@code rule} é nulo quando quem recusou foi a própria URL, não uma regra. */
public record AccessDenial(UrlAccessRuleTypeEnum rule, String message, int status) {
}

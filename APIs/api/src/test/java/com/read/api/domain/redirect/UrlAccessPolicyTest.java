package com.read.api.domain.redirect;

import com.read.api.domain.enums.BrowserEnum;
import com.read.api.domain.enums.OperatingSystemEnum;
import com.read.api.domain.enums.UrlAccessRuleTypeEnum;
import com.read.api.domain.enums.UrlAccessTypeEnum;
import com.read.api.domain.enums.UrlStatusEnum;
import com.read.api.domain.model.UrlAccessRuleModel;
import com.read.api.domain.model.UrlModel;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

import static com.read.api.domain.enums.UrlAccessRuleTypeEnum.*;
import static org.assertj.core.api.Assertions.assertThat;

class UrlAccessPolicyTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 26, 12, 0);
    private static final long OWNER = 7;

    private final AtomicLong visits = new AtomicLong();
    private final UrlAccessPolicy policy = new UrlAccessPolicy(
            (password, hash) -> hash.equals("hash:" + password), (url, ip) -> visits.incrementAndGet());
    private final UrlModel url = new UrlModel();

    @BeforeEach
    void setUp() {
        url.setId(1L);
        url.setUserId(OWNER);
        url.setStatus(UrlStatusEnum.ACTIVE);
        url.setAccessType(UrlAccessTypeEnum.PUBLIC);
    }

    @Test
    void shouldAllowPublicUrlWithoutRules() {
        assertThat(status(anonymous())).isEqualTo(0);
    }

    @ParameterizedTest
    @EnumSource(value = UrlStatusEnum.class, names = "ACTIVE", mode = EnumSource.Mode.EXCLUDE)
    void shouldDenyInactiveUrl(UrlStatusEnum status) {
        url.setStatus(status);
        assertThat(status(anonymous())).isEqualTo(410);
    }

    @Test
    void shouldDenyUrlPastItsDeadline() {
        url.setExpiresAt(NOW);
        assertThat(status(anonymous())).isEqualTo(410);
        url.setExpiresAt(NOW.plusSeconds(1));
        assertThat(status(anonymous())).isEqualTo(0);
    }

    @Test
    void shouldOpenPrivateUrlOnlyForOwnerAndAdmin() {
        url.setAccessType(UrlAccessTypeEnum.PRIVATE);
        assertThat(status(anonymous())).isEqualTo(401);
        assertThat(status(user(99, false))).isEqualTo(403);
        assertThat(status(user(OWNER, false))).isEqualTo(0);
        assertThat(status(user(99, true))).isEqualTo(0);
    }

    @ParameterizedTest
    @CsvSource(value = {"NULL,401", "wrong,401", "right,0"}, nullValues = "NULL")
    void shouldAskForTheUrlPassword(String password, int expected) {
        url.setAccessType(UrlAccessTypeEnum.PASSWORD_PROTECTED);
        url.setPasswordHash("hash:right");
        assertThat(status(withPassword(password))).isEqualTo(expected);
    }

    @Test
    void shouldAskForPasswordEvenWhenAccessTypeStayedPublic() {
        url.setPasswordHash("hash:right");
        assertThat(status(anonymous())).isEqualTo(401);
    }

    @Test
    void shouldDenyProtectedUrlWithoutStoredPassword() {
        url.setAccessType(UrlAccessTypeEnum.PASSWORD_PROTECTED);
        assertThat(status(withPassword("anything"))).isEqualTo(401);
    }

    @ParameterizedTest
    @CsvSource({
            "PASSWORD,hash:right,401", "REQUIRE_AUTH,true,401",
            "IP_BLOCK,10.0.0.1,403", "IP_BLOCK,10.0.0.2,0", "IP_ALLOW,10.0.0.1,0", "IP_ALLOW,10.0.0.2,403",
            "COUNTRY_BLOCK,BR,0", "COUNTRY_ALLOW,BR,403",
            "USER_AGENT_BLOCK,curl,403", "USER_AGENT_BLOCK,firefox,403", "USER_AGENT_BLOCK,wget,0",
            "EXPIRES_AT,2026-12-26T11:59:59,410", "EXPIRES_AT,2026-12-26T12:00:01,0"
    })
    void shouldApplyRule(UrlAccessRuleTypeEnum type, String value, int expected) {
        assertThat(status(anonymous(), rule(type, value))).isEqualTo(expected);
    }

    @Test
    void shouldAllowWhenAnyOfTheAllowRulesMatches() {
        assertThat(status(anonymous(), rule(IP_ALLOW, "10.0.0.9"), rule(IP_ALLOW, "10.0.0.1"))).isEqualTo(0);
    }

    @Test
    void shouldIgnoreRuleOutOfForce() {
        UrlAccessRuleModel off = rule(IP_BLOCK, "10.0.0.1");
        off.setActive(false);
        UrlAccessRuleModel old = rule(IP_BLOCK, "10.0.0.1");
        old.setExpiresAt(NOW);
        assertThat(status(anonymous(), off, old)).isEqualTo(0);
    }

    @Test
    void shouldKeepLinkExpiredAfterTheDeadlineOfTheRule() {
        UrlAccessRuleModel rule = rule(EXPIRES_AT, "any text");
        rule.setExpiresAt(NOW.minusDays(10));
        assertThat(status(anonymous(), rule)).isEqualTo(410);
    }

    @Test
    void shouldLimitVisitsWithoutSpendingQuotaOnDeniedOnes() {
        assertThat(status(anonymous(), rule(RATE_LIMIT, "2"), rule(IP_BLOCK, "10.0.0.1"))).isEqualTo(403);
        assertThat(visits).hasValue(0);

        assertThat(status(anonymous(), rule(RATE_LIMIT, "2"))).isEqualTo(0);
        assertThat(status(anonymous(), rule(RATE_LIMIT, "2"))).isEqualTo(0);
        assertThat(status(anonymous(), rule(RATE_LIMIT, "2"))).isEqualTo(429);
    }

    private int status(Visitor visitor, UrlAccessRuleModel... rules) {
        return policy.evaluate(new RedirectSnapshot(url, List.of(rules), List.of()), visitor, NOW)
                .map(AccessDenial::status).orElse(0);
    }

    private static UrlAccessRuleModel rule(UrlAccessRuleTypeEnum type, String value) {
        UrlAccessRuleModel rule = new UrlAccessRuleModel();
        rule.setType(type);
        rule.setRuleValue(value);
        rule.setActive(true);
        return rule;
    }

    private static Visitor anonymous() {
        return withPassword(null);
    }

    private static Visitor withPassword(String password) {
        return new Visitor("10.0.0.1", "curl/8 Firefox/1", null, null, null, OperatingSystemEnum.LINUX, BrowserEnum.FIREFOX, null, false, password);
    }

    private static Visitor user(long id, boolean admin) {
        return new Visitor("10.0.0.1", "x", null, null, null, null, null, id, admin, null);
    }
}

package com.read.api.domain.redirect;

import com.read.api.domain.enums.BrowserEnum;
import com.read.api.domain.enums.MatchTypeEnum;
import com.read.api.domain.enums.OperatingSystemEnum;
import com.read.api.domain.model.UrlModel;
import com.read.api.domain.model.UrlRedirectRuleModel;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class RedirectRuleSelectorTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 26, 12, 0);

    private final RedirectRuleSelector selector = new RedirectRuleSelector();

    @Test
    void shouldUseOriginalUrlWhenNothingMatches() {
        assertThat(select(rule("ios", 9, OperatingSystemEnum.IOS))).isEqualTo("original");
    }

    @Test
    void shouldPreferHighestPriority() {
        assertThat(select(rule("low", 1, null), rule("high", 5, null), rule("ios", 9, OperatingSystemEnum.IOS))).isEqualTo("high");
    }

    @Test
    void shouldTreatBlankAndMissingFieldsAsAny() {
        UrlRedirectRuleModel rule = rule("any", 1, null);
        rule.setCountryCode("");
        rule.setPriority(null);
        assertThat(select(rule)).isEqualTo("any");
    }

    @Test
    void shouldInvertTheMatchWhenTypeIsNot() {
        UrlRedirectRuleModel rule = rule("not-ios", 1, OperatingSystemEnum.IOS);
        rule.setMatchType(MatchTypeEnum.NOT);
        assertThat(select(rule)).isEqualTo("not-ios");
    }

    @Test
    void shouldRespectPeriod() {
        UrlRedirectRuleModel future = rule("future", 1, null);
        future.setStartAt(NOW.plusSeconds(1));
        UrlRedirectRuleModel past = rule("past", 1, null);
        past.setEndAt(NOW.minusSeconds(1));
        assertThat(select(future, past)).isEqualTo("original");
    }

    @ParameterizedTest
    @CsvSource(nullValues = "NULL", value = {
            "Mozilla/5.0 (Windows NT 10.0) Chrome/120 Safari/537 Edg/120, EDGE, WINDOWS",
            "Mozilla/5.0 (Linux; Android 14) Chrome/120 Mobile Safari/537, CHROME, ANDROID",
            "Mozilla/5.0 (iPhone; CPU iPhone OS 17_0 like Mac OS X) Version/17 Safari/604, SAFARI, IOS",
            "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15) Firefox/121, FIREFOX, MACOS",
            "Mozilla/5.0 (X11; Linux x86_64) Chrome/120 Safari/537 OPR/106, OPERA, LINUX",
            "Googlebot/2.1, BOT, OTHER", "curl/8, OTHER, OTHER", "NULL, NULL, NULL"
    })
    void shouldRecognizeUserAgent(String userAgent, BrowserEnum browser, OperatingSystemEnum os) {
        assertThat(UserAgentParser.browser(userAgent)).isEqualTo(browser);
        assertThat(UserAgentParser.os(userAgent)).isEqualTo(os);
    }

    private String select(UrlRedirectRuleModel... rules) {
        UrlModel url = new UrlModel();
        url.setOriginalUrl("original");
        Visitor visitor = new Visitor("1.1.1.1", "", null, null, null, OperatingSystemEnum.LINUX, BrowserEnum.CHROME, null, false, null);
        return selector.select(new RedirectSnapshot(url, List.of(), List.of(rules)), visitor, NOW);
    }

    private static UrlRedirectRuleModel rule(String target, int priority, OperatingSystemEnum os) {
        UrlRedirectRuleModel rule = new UrlRedirectRuleModel();
        rule.setActive(true);
        rule.setRedirectUrl(target);
        rule.setPriority(priority);
        rule.setOs(os);
        rule.setMatchType(MatchTypeEnum.EXACT);
        return rule;
    }
}

package com.read.api.application.usecase.services.url;

import com.read.api.api.dto.url.AccessContextDTO;
import com.read.api.application.usecase.base.BaseUseCaseTest;
import com.read.api.application.usecase.impl.url.FindUrlByShortCodeUseCaseImpl;
import com.read.api.application.usecase.interfaces.urlAccessRule.FindAllUrlAccessRuleByUrlIdUseCase;
import com.read.api.domain.enums.DeviceTypeEnum;
import com.read.api.domain.enums.UrlAccessRuleTypeEnum;
import com.read.api.domain.enums.UrlAccessTypeEnum;
import com.read.api.domain.enums.UrlStatusEnum;
import com.read.api.domain.event.UrlClickedEvent;
import com.read.api.domain.model.UrlAccessRuleModel;
import com.read.api.domain.model.UrlModel;
import com.read.api.domain.model.UrlRedirectRuleModel;
import com.read.api.domain.model.UrlResolutionModel;
import com.read.api.domain.repository.UrlRedirectRuleRepository;
import com.read.api.domain.repository.UrlRepository;
import com.read.api.domain.service.UrlClickPublisher;
import com.read.api.domain.service.UrlResolutionCacheService;
import com.read.api.utils.result.Result;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class FindUrlByShortCodeUseCaseImplTest extends BaseUseCaseTest {

    @Mock
    private UrlRepository repository;

    @Mock
    private FindAllUrlAccessRuleByUrlIdUseCase findAllUrl;

    @Mock
    private UrlRedirectRuleRepository urlRedirectRuleRepository;

    @Mock
    private UrlResolutionCacheService cache;

    @Mock
    private UrlClickPublisher clickPublisher;

    @Spy
    private PasswordEncoder passwordEncoder = new BCryptPasswordEncoder(4);

    @InjectMocks
    private FindUrlByShortCodeUseCaseImpl useCase;

    private UrlModel url;

    @BeforeEach
    void setUp() {
        url = createUrl();
        url.setUserId(7L);
        url.setStatus(UrlStatusEnum.ACTIVE);
    }

    @Test
    void should_redirect_with_302_and_publish_click() {
        given(List.of(), List.of());

        Result<UrlModel> result = useCase.execute("abc", new Context().build());

        assertTrue(result.isSuccess());
        assertEquals(302, result.getStatusCode());
        assertEquals(url.getOriginalUrl(), result.getValue().getOriginalUrl());

        UrlClickedEvent event = publishedClick();
        assertEquals(url.getId(), event.urlId());
        assertNull(event.blockedBy());
        assertFalse(event.redirectCounted());
    }

    @Test
    void should_cache_the_resolution_when_it_is_not_cached() {
        UrlAccessRuleModel rule = rule(UrlAccessRuleTypeEnum.COUNTRY_BLOCK, "BR");

        when(cache.find("abc")).thenReturn(Optional.empty());
        when(repository.findByShortCode("abc")).thenReturn(Optional.of(url));
        when(findAllUrl.execute(url.getId())).thenReturn(List.of(rule));
        when(urlRedirectRuleRepository.findActiveRulesByUrlId(url.getId())).thenReturn(List.of());

        useCase.execute("abc", new Context().country("US").build());

        verify(cache).save("abc", new UrlResolutionModel(url, List.of(rule), List.of()));
    }

    @Test
    void should_evaluate_the_rules_even_when_it_comes_from_cache() {
        given(List.of(rule(UrlAccessRuleTypeEnum.COUNTRY_BLOCK, "BR")), List.of());

        assertDenied(new Context().country("BR").build(), 403, "This country is blocked");

        verifyNoInteractions(repository);
    }

    @Test
    void should_return_failure_when_url_not_found() {
        when(cache.find("abc")).thenReturn(Optional.empty());
        when(repository.findByShortCode("abc")).thenReturn(Optional.empty());

        Result<UrlModel> result = useCase.execute("abc", new Context().build());

        assertEquals(404, result.getStatusCode());
        verifyNoInteractions(clickPublisher);
    }

    @Test
    void should_return_failure_when_url_is_not_active() {
        url.setStatus(UrlStatusEnum.DELETED);
        given(List.of(), List.of());

        Result<UrlModel> result = useCase.execute("abc", new Context().build());

        assertEquals(400, result.getStatusCode());
        assertEquals("Url is DELETED", result.getMessage());
    }

    @Test
    void should_block_when_the_url_is_expired() {
        url.setExpiresAt(LocalDateTime.now().minusSeconds(1));
        given(List.of(), List.of());

        assertDenied(new Context().build(), 403, "Link expired");
    }

    @Test
    void should_block_when_the_expires_at_rule_is_over() {
        UrlAccessRuleModel rule = rule(UrlAccessRuleTypeEnum.EXPIRES_AT, "any text");
        rule.setExpiresAt(LocalDateTime.now().minusDays(1));
        given(List.of(rule), List.of());

        assertDenied(new Context().build(), 403, "Link expired");
        assertEquals(UrlAccessRuleTypeEnum.EXPIRES_AT, publishedClick().blockedBy());
    }

    @Test
    void should_ignore_a_rule_that_is_no_longer_valid() {
        UrlAccessRuleModel rule = rule(UrlAccessRuleTypeEnum.COUNTRY_BLOCK, "BR");
        rule.setExpiresAt(LocalDateTime.now().minusDays(1));
        given(List.of(rule), List.of());

        assertTrue(useCase.execute("abc", new Context().country("BR").build()).isSuccess());
    }

    @Test
    void should_accept_any_of_the_allowed_countries() {
        given(List.of(
                rule(UrlAccessRuleTypeEnum.COUNTRY_ALLOW, "US"),
                rule(UrlAccessRuleTypeEnum.COUNTRY_ALLOW, "BR")
        ), List.of());

        assertTrue(useCase.execute("abc", new Context().country("BR").build()).isSuccess());
        assertTrue(useCase.execute("abc", new Context().country("US").build()).isSuccess());
        assertEquals(403, useCase.execute("abc", new Context().country("FR").build()).getStatusCode());
        assertEquals(400, useCase.execute("abc", new Context().build()).getStatusCode());
    }

    @Test
    void should_accept_any_of_the_allowed_ips() {
        given(List.of(
                rule(UrlAccessRuleTypeEnum.IP_ALLOW, "1.1.1.1"),
                rule(UrlAccessRuleTypeEnum.IP_ALLOW, "2.2.2.2")
        ), List.of());

        assertTrue(useCase.execute("abc", new Context().ip("2.2.2.2").build()).isSuccess());
        assertEquals(403, useCase.execute("abc", new Context().ip("3.3.3.3").build()).getStatusCode());
    }

    @Test
    void should_check_the_password_of_the_rule() {
        given(List.of(rule(UrlAccessRuleTypeEnum.PASSWORD, passwordEncoder.encode("right"))), List.of());

        assertTrue(useCase.execute("abc", new Context().password("right").build()).isSuccess());

        Result<UrlModel> wrong = useCase.execute("abc", new Context().password("wrong").build());
        assertEquals(401, wrong.getStatusCode());
        assertEquals("Invalid password", wrong.getMessage());

        Result<UrlModel> missing = useCase.execute("abc", new Context().build());
        assertEquals(401, missing.getStatusCode());
        assertEquals("Password required", missing.getMessage());
    }

    @Test
    void should_accept_the_plain_password_of_old_rules() {
        given(List.of(rule(UrlAccessRuleTypeEnum.PASSWORD, "right")), List.of());

        assertTrue(useCase.execute("abc", new Context().password("right").build()).isSuccess());
        assertEquals(401, useCase.execute("abc", new Context().password("wrong").build()).getStatusCode());
    }

    @Test
    void should_check_the_password_of_the_url() {
        url.setAccessType(UrlAccessTypeEnum.PASSWORD_PROTECTED);
        url.setPasswordHash(passwordEncoder.encode("right"));
        given(List.of(), List.of());

        assertTrue(useCase.execute("abc", new Context().password("right").build()).isSuccess());
        assertEquals(401, useCase.execute("abc", new Context().password("wrong").build()).getStatusCode());
    }

    @Test
    void should_only_open_a_private_url_for_the_owner_or_admin() {
        url.setAccessType(UrlAccessTypeEnum.PRIVATE);
        given(List.of(), List.of());

        assertEquals(401, useCase.execute("abc", new Context().build()).getStatusCode());
        assertEquals(403, useCase.execute("abc", new Context().user(8L, false).build()).getStatusCode());
        assertTrue(useCase.execute("abc", new Context().user(7L, false).build()).isSuccess());
        assertTrue(useCase.execute("abc", new Context().user(8L, true).build()).isSuccess());
    }

    @Test
    void should_require_authentication() {
        given(List.of(rule(UrlAccessRuleTypeEnum.REQUIRE_AUTH, "true")), List.of());

        assertDenied(new Context().build(), 401, "Authentication required");
    }

    @Test
    void should_rate_limit_request() {
        given(List.of(rule(UrlAccessRuleTypeEnum.RATE_LIMIT, "10")), List.of());
        when(redis.increment(anyString(), eq(Duration.ofMinutes(1)))).thenReturn(11L);

        assertDenied(new Context().ip("127.0.0.1").build(), 429, "Too many requests");
    }

    @Test
    void should_count_the_redirect_in_the_request_when_it_has_max_clicks() {
        given(List.of(rule(UrlAccessRuleTypeEnum.MAX_CLICKS, "5")), List.of());
        when(repository.registerLimitedRedirect(url.getId(), 5L)).thenReturn(true);

        assertTrue(useCase.execute("abc", new Context().build()).isSuccess());
        assertTrue(publishedClick().redirectCounted());
    }

    @Test
    void should_block_when_max_clicks_was_reached() {
        given(List.of(rule(UrlAccessRuleTypeEnum.MAX_CLICKS, "5")), List.of());
        when(repository.registerLimitedRedirect(url.getId(), 5L)).thenReturn(false);

        assertDenied(new Context().build(), 403, "Maximum clicks reached");
    }

    @Test
    void should_not_consume_a_click_when_another_rule_blocks() {
        given(List.of(
                rule(UrlAccessRuleTypeEnum.MAX_CLICKS, "5"),
                rule(UrlAccessRuleTypeEnum.REQUIRE_AUTH, "true")
        ), List.of());

        assertDenied(new Context().build(), 401, "Authentication required");

        verify(repository, never()).registerLimitedRedirect(anyLong(), anyLong());
    }

    @Test
    void should_use_the_matching_redirect_rule_with_highest_priority() {
        UrlRedirectRuleModel low = redirectRule("BR", "https://low.example.com", 1);
        UrlRedirectRuleModel high = redirectRule("BR", "https://high.example.com", 10);
        UrlRedirectRuleModel other = redirectRule("US", "https://us.example.com", 100);
        given(List.of(), List.of(low, high, other));

        Result<UrlModel> result = useCase.execute("abc", new Context().country("BR").build());

        assertEquals(302, result.getStatusCode());
        assertEquals("https://high.example.com", result.getValue().getOriginalUrl());
    }

    @Test
    void should_treat_blank_criteria_as_absent() {
        // The CDC converts null to an empty text
        UrlRedirectRuleModel rule = redirectRule("", "https://any.example.com", 1);
        rule.setRegion("");
        given(List.of(), List.of(rule));

        assertEquals(
                "https://any.example.com",
                useCase.execute("abc", new Context().build()).getValue().getOriginalUrl()
        );
    }

    private void given(List<UrlAccessRuleModel> accessRules, List<UrlRedirectRuleModel> redirectRules) {
        when(cache.find("abc")).thenReturn(Optional.of(new UrlResolutionModel(url, accessRules, redirectRules)));
    }

    private void assertDenied(AccessContextDTO dto, int statusCode, String message) {
        Result<UrlModel> result = useCase.execute("abc", dto);

        assertTrue(result.isFailure());
        assertEquals(statusCode, result.getStatusCode());
        assertEquals(message, result.getMessage());
        verify(clickPublisher).publish(any());
    }

    private UrlClickedEvent publishedClick() {
        ArgumentCaptor<UrlClickedEvent> captor = ArgumentCaptor.forClass(UrlClickedEvent.class);
        verify(clickPublisher).publish(captor.capture());

        return captor.getValue();
    }

    private UrlAccessRuleModel rule(UrlAccessRuleTypeEnum type, String value) {
        UrlAccessRuleModel rule = new UrlAccessRuleModel();
        rule.setType(type);
        rule.setRuleValue(value);
        rule.setActive(true);

        return rule;
    }

    private UrlRedirectRuleModel redirectRule(String country, String redirectUrl, int priority) {
        UrlRedirectRuleModel rule = new UrlRedirectRuleModel();
        rule.setActive(true);
        rule.setPriority(priority);
        rule.setCountryCode(country);
        rule.setRedirectUrl(redirectUrl);

        return rule;
    }

    private static class Context {
        private String ip;
        private String country;
        private String password;
        private Long userId;
        private boolean admin;

        Context ip(String value) { ip = value; return this; }
        Context country(String value) { country = value; return this; }
        Context password(String value) { password = value; return this; }
        Context user(Long id, boolean isAdmin) { userId = id; admin = isAdmin; return this; }

        AccessContextDTO build() {
            return new AccessContextDTO(
                    Optional.ofNullable(ip),
                    Optional.ofNullable(country),
                    Optional.empty(),
                    Optional.empty(),
                    Optional.empty(),
                    Optional.empty(),
                    Optional.of(DeviceTypeEnum.DESKTOP),
                    Optional.empty(),
                    Optional.of(userId != null),
                    Optional.ofNullable(userId),
                    Optional.of(admin),
                    Optional.ofNullable(password)
            );
        }
    }
}

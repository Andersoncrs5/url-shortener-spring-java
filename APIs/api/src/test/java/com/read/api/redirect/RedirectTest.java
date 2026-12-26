package com.read.api.redirect;

import com.read.api.api.base.BaseIntegrationTest;
import com.read.api.application.usecase.interfaces.url.SaveUrlUseCase;
import com.read.api.application.usecase.interfaces.urlAccessRule.SaveUrlAccessRuleUseCase;
import com.read.api.domain.enums.UrlAccessRuleTypeEnum;
import com.read.api.domain.enums.UrlAccessTypeEnum;
import com.read.api.domain.enums.UrlStatusEnum;
import com.read.api.domain.model.UrlAccessRuleModel;
import com.read.api.domain.model.UrlModel;
import com.read.api.domain.model.UserModel;
import com.read.api.support.TestTokens;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** As regras valem em toda visita: cada caso abre o link antes, para o dado já estar em cache. */
class RedirectTest extends BaseIntegrationTest {

    @Autowired SaveUrlUseCase saveUrl;
    @Autowired SaveUrlAccessRuleUseCase saveRule;
    @Autowired PasswordEncoder encoder;

    @Test
    void shouldAnswerFoundWithLocationOnBothRoutes() throws Exception {
        UrlModel url = url(UrlAccessTypeEnum.PUBLIC);
        for (String route : List.of("/", "/v1/url/r/")) {
            mockMvc.perform(get(route + url.getShortCode()))
                    .andExpect(status().isFound())
                    .andExpect(header().string("Location", url.getOriginalUrl()))
                    .andExpect(header().string("Cache-Control", containsString("no-store")));
        }
    }

    @Test
    void shouldCountVisits() throws Exception {
        UrlModel url = url(UrlAccessTypeEnum.PUBLIC);
        open(url, 302);
        mockMvc.perform(visit(url).header("User-Agent", "Mozilla/5.0 (Windows NT 10.0) Firefox/121")).andExpect(status().isFound());

        UrlModel found = urlRepository.findById(url.getId()).orElseThrow();
        assertThat(found.getMetric().getRedirects()).isEqualTo(2);
        assertThat(found.getMetric().getBrowsers()).containsValue(1L);
        assertThat(found.getLastAccessAt()).isNotNull();
    }

    @Test
    void shouldApplyRuleCreatedAfterTheFirstVisit() throws Exception {
        UrlModel url = url(UrlAccessTypeEnum.PUBLIC);
        open(url, 302);
        rule(url, UrlAccessRuleTypeEnum.IP_BLOCK, "127.0.0.1");
        open(url, 403);
        assertThat(urlRepository.findById(url.getId()).orElseThrow().getMetric().getBlockedByRule())
                .containsEntry(UrlAccessRuleTypeEnum.IP_BLOCK, 1L);
    }

    @Test
    void shouldStopRedirectingWhenUrlIsDisabled() throws Exception {
        UrlModel url = url(UrlAccessTypeEnum.PUBLIC);
        open(url, 302);
        url.setStatus(UrlStatusEnum.DISABLED);
        saveUrl.execute(url);
        open(url, 410);
    }

    @Test
    void shouldAskForPasswordOnEveryVisit() throws Exception {
        UrlModel url = url(UrlAccessTypeEnum.PASSWORD_PROTECTED);
        mockMvc.perform(visit(url).header("X-Url-Password", "1234")).andExpect(status().isFound());
        open(url, 401);
        mockMvc.perform(visit(url).header("X-Url-Password", "4321")).andExpect(status().isUnauthorized());
    }

    @Test
    void shouldOpenPrivateLinkOnlyForItsOwner() throws Exception {
        UserModel owner = createUserWithRoles("USER");
        UrlModel url = url(UrlAccessTypeEnum.PRIVATE);
        url.setUserId(owner.getId());
        saveUrl.execute(url);

        open(url, 401);
        mockMvc.perform(visit(url).header("Authorization", "Bearer " + TestTokens.access(createUserWithRoles("USER")))).andExpect(status().isForbidden());
        mockMvc.perform(visit(url).header("Authorization", "Bearer " + TestTokens.access(owner))).andExpect(status().isFound());
    }

    @Test
    void shouldNeverPassTheClickLimitUnderConcurrency() throws Exception {
        UrlModel url = url(UrlAccessTypeEnum.PUBLIC);
        rule(url, UrlAccessRuleTypeEnum.MAX_CLICKS, "5");

        try (var pool = Executors.newFixedThreadPool(8)) {
            List<Callable<Integer>> visits = IntStream.range(0, 30).<Callable<Integer>>mapToObj(i ->
                    () -> mockMvc.perform(visit(url)).andReturn().getResponse().getStatus()).toList();
            long redirected = pool.invokeAll(visits).stream().filter(f -> f.resultNow() == 302).count();
            assertThat(redirected).isEqualTo(5);
        }
        open(url, 410);
    }

    @Test
    void shouldLimitVisitsPerMinute() throws Exception {
        UrlModel url = url(UrlAccessTypeEnum.PUBLIC);
        rule(url, UrlAccessRuleTypeEnum.RATE_LIMIT, "2");
        open(url, 302);
        open(url, 302);
        open(url, 429);
    }

    @Test
    void shouldNotTrustForwardedHeaderFromTheVisitor() throws Exception {
        UrlModel url = url(UrlAccessTypeEnum.PUBLIC);
        rule(url, UrlAccessRuleTypeEnum.IP_BLOCK, "127.0.0.1");
        mockMvc.perform(visit(url).header("X-Forwarded-For", "8.8.8.8")).andExpect(status().isForbidden());
    }

    @Test
    void shouldRefuseTargetThatIsNotHttp() throws Exception {
        UrlModel url = url(UrlAccessTypeEnum.PUBLIC);
        url.setOriginalUrl("javascript:alert(1)");
        saveUrl.execute(url);
        mockMvc.perform(visit(url)).andExpect(status().is(422)).andExpect(header().doesNotExist("Location"));
    }

    private void open(UrlModel url, int expected) throws Exception {
        mockMvc.perform(visit(url)).andExpect(status().is(expected));
    }

    private static MockHttpServletRequestBuilder visit(UrlModel url) {
        return get("/" + url.getShortCode());
    }

    private UrlModel url(UrlAccessTypeEnum type) {
        UrlModel url = createUrl();
        url.setAccessType(type);
        url.setPasswordHash(type == UrlAccessTypeEnum.PASSWORD_PROTECTED ? encoder.encode("1234") : null);
        saveUrl.execute(url);
        return url;
    }

    private void rule(UrlModel url, UrlAccessRuleTypeEnum type, String value) {
        UrlAccessRuleModel rule = new UrlAccessRuleModel();
        rule.setId(generator.nextId());
        rule.setUrlId(url.getId());
        rule.setType(type);
        rule.setRuleValue(value);
        rule.setActive(true);
        saveRule.execute(rule);
    }
}

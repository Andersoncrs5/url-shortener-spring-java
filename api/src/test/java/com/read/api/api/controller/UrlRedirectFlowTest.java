package com.read.api.api.controller;

import com.read.api.api.base.BaseIntegrationTest;
import com.read.api.application.usecase.interfaces.url.DeleteUrlByIdUseCase;
import com.read.api.application.usecase.interfaces.url.SaveUrlUseCase;
import com.read.api.application.usecase.interfaces.urlAccessRule.InsertUrlAccessRuleUseCase;
import com.read.api.domain.enums.UrlAccessRuleTypeEnum;
import com.read.api.domain.enums.UrlStatusEnum;
import com.read.api.domain.model.UrlAccessRuleModel;
import com.read.api.domain.model.UrlModel;
import com.read.api.domain.model.UserModel;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.Duration;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

public class UrlRedirectFlowTest extends BaseIntegrationTest {

    private static final String IPHONE = "Mozilla/5.0 (iPhone; CPU iPhone OS 17_0 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/17.0 Mobile/15E148 Safari/604.1";

    @Autowired private InsertUrlAccessRuleUseCase insertRule;
    @Autowired private SaveUrlUseCase saveUrl;
    @Autowired private DeleteUrlByIdUseCase deleteUrl;

    @Test
    void shouldApplyARuleCreatedAfterTheUrlWasCached() throws Exception {
        UrlModel url = createUrl();
        open(url, 302);

        insertRule.execute(rule(url, UrlAccessRuleTypeEnum.REQUIRE_AUTH, "true"));

        open(url, 401);
    }

    @Test
    void shouldStopToOpenWhenTheUrlIsDisabledOrDeleted() throws Exception {
        UrlModel url = createUrl();
        open(url, 302);

        url.setStatus(UrlStatusEnum.DISABLED);
        saveUrl.execute(url);
        open(url, 400);

        deleteUrl.execute(url.getId());
        open(url, 404);
    }

    @Test
    void shouldNeverExceedMaxClicksWithConcurrentRequests() throws Exception {
        UrlModel url = createUrl();
        insertRule.execute(rule(url, UrlAccessRuleTypeEnum.MAX_CLICKS, "5"));

        try (var executor = Executors.newFixedThreadPool(10)) {
            var tasks = IntStream.range(0, 20)
                    .mapToObj(i -> (Callable<Integer>) () -> mockMvc.perform(get("/v1/url/r/" + url.getShortCode()))
                            .andReturn().getResponse().getStatus())
                    .toList();

            long redirects = 0;
            for (var future : executor.invokeAll(tasks)) if (future.get() == 302) redirects++;

            assertThat(redirects).isEqualTo(5);
        }

        assertThat(urlRepository.findById(url.getId()).orElseThrow().getMetric().getRedirects()).isEqualTo(5);
    }

    @Test
    void shouldAggregateTheClicksAndShowThemOnlyToTheOwner() throws Exception {
        UserModel owner = createUserFast();
        UrlModel url = createUrl();
        url.setUserId(owner.getId());
        saveUrl.execute(url);

        for (int i = 0; i < 3; i++) {
            mockMvc.perform(get("/v1/url/r/" + url.getShortCode())
                            .header("User-Agent", IPHONE)
                            .header("Referer", "https://news.example.com/some/path?token=1"))
                    .andExpect(status().isFound());
        }

        String path = "/v1/url/" + url.getId() + "/analytics";

        await().atMost(Duration.ofSeconds(20)).untilAsserted(() ->
                mockMvc.perform(get(path).header("Authorization", "Bearer " + tokenService.generateToken(owner)))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.data.totalClicks").value(3))
                        .andExpect(jsonPath("$.data.clicksByHour[0].clicks").value(3))
                        .andExpect(jsonPath("$.data.clicksByCountry.UNKNOWN").value(3))
                        .andExpect(jsonPath("$.data.clicksByDevice.MOBILE").value(3))
                        .andExpect(jsonPath("$.data.clicksByReferrer['news.example.com']").value(3))
        );

        UrlModel saved = urlRepository.findById(url.getId()).orElseThrow();
        assertThat(saved.getMetric().getRedirects()).isEqualTo(3);
        assertThat(saved.getLastAccessAt()).isNotNull();

        mockMvc.perform(get(path).header("Authorization", "Bearer " + createUser())).andExpect(status().isNotFound());
        mockMvc.perform(get(path)).andExpect(status().isUnauthorized());
    }

    @Test
    void shouldOnlyReadTheOwnUrlsWithoutThePasswordHash() throws Exception {
        UserModel owner = createUserFast();
        UrlModel own = createUrl();
        own.setUserId(owner.getId());
        saveUrl.execute(own);
        UrlModel other = createUrl();
        String token = "Bearer " + tokenService.generateToken(owner);

        mockMvc.perform(get("/v1/url").param("userId", "1").header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].shortCode").value(own.getShortCode()))
                .andExpect(jsonPath("$.content[0].passwordHash").doesNotExist());

        mockMvc.perform(get("/v1/url/" + other.getId()).header("Authorization", token)).andExpect(status().isNotFound());

        insertRule.execute(rule(other, UrlAccessRuleTypeEnum.REQUIRE_AUTH, "true"));
        insertRule.execute(rule(own, UrlAccessRuleTypeEnum.REQUIRE_AUTH, "true"));

        mockMvc.perform(get("/v1/url-access-rule").header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1));
        mockMvc.perform(get("/v1/url-access-rule").param("urlId", other.getId().toString()).header("Authorization", token))
                .andExpect(jsonPath("$.content.length()").value(0));

        mockMvc.perform(get("/v1/dead-letter-event").header("Authorization", token)).andExpect(status().isForbidden());
        mockMvc.perform(get("/v1/user").header("X-Idempotency-Key", "k").header("Authorization", token))
                .andExpect(status().isForbidden());
    }

    private void open(UrlModel url, int expectedStatus) throws Exception {
        mockMvc.perform(get("/v1/url/r/" + url.getShortCode())).andExpect(status().is(expectedStatus));
    }

    private UrlAccessRuleModel rule(UrlModel url, UrlAccessRuleTypeEnum type, String value) {
        UrlAccessRuleModel rule = new UrlAccessRuleModel();
        rule.setId(generator.nextId());
        rule.setUrlId(url.getId());
        rule.setType(type);
        rule.setRuleValue(value);
        rule.setActive(true);

        return rule;
    }
}

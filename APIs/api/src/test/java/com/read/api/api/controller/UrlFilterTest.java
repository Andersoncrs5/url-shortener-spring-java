package com.read.api.api.controller;

import com.read.api.api.base.BaseIntegrationTest;
import com.read.api.domain.enums.UrlStatusEnum;
import com.read.api.domain.model.UrlModel;
import com.read.api.domain.model.UserModel;
import com.read.api.support.TestTokens;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.web.servlet.ResultActions;

import java.time.LocalDateTime;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class UrlFilterTest extends BaseIntegrationTest {

    UserModel owner;

    @BeforeEach
    void setUp() {
        owner = createUserWithRoles("USER");
        url("Promo (natal)", UrlStatusEnum.ACTIVE, "java", "spring");
        url("Blog a.c", UrlStatusEnum.DISABLED, "java");
        url("Blog abc", UrlStatusEnum.EXPIRED);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "title=blog|2", "title=a.c|1", "title=(natal|1", "title=.*|0", "search=PROMO|1", "search=example.com|3",
            "status=ACTIVE|1", "statuses=ACTIVE,DISABLED|2", "tags=java|2", "tags=java,spring&matchAllTags=true|1",
            "createdAtAfter=2026-01-01T00:00:00&createdAtBefore=2026-01-02T23:59:59|2", "size=1|1", "page=1&size=2|1", "|3"
    })
    void shouldFilter(String query, int expected) throws Exception {
        list(query == null ? "" : query).andExpect(status().isOk()).andExpect(jsonPath("$.content", hasSize(expected)));
    }

    @Test
    void shouldCountWhatIsBeyondThePage() throws Exception {
        list("size=2").andExpect(jsonPath("$.totalElements").value(3));
        list("page=9&size=2").andExpect(jsonPath("$.totalElements").value(3));
    }

    @ParameterizedTest
    @ValueSource(strings = {"size=0", "size=101", "page=-1", "page=abc", "orderBy=nope", "status=nope",
            "createdAtAfter=2026-02-01T00:00:00&createdAtBefore=2026-01-01T00:00:00"})
    void shouldRefuseInvalidInput(String query) throws Exception {
        list(query).andExpect(status().isBadRequest());
    }

    @Test
    void shouldRefuseHugeText() throws Exception {
        list("title=" + "a".repeat(201)).andExpect(status().isBadRequest());
    }

    private ResultActions list(String query) throws Exception {
        return mockMvc.perform(get(java.net.URI.create("/v1/url?" + query.replace(" ", "%20")))
                .header("Authorization", "Bearer " + TestTokens.access(owner)));
    }

    private int day;

    private void url(String title, UrlStatusEnum status, String... tags) {
        UrlModel url = createUrl();
        url.setUserId(owner.getId());
        url.setTitle(title);
        url.setStatus(status);
        url.setCreatedAt(LocalDateTime.of(2026, 1, ++day, 12, 0));
        for (String tag : tags) url.addTag(tag);
        urlRepository.save(url);
    }
}

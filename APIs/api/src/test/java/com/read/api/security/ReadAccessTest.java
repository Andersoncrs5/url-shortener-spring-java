package com.read.api.security;

import com.read.api.api.base.BaseIntegrationTest;
import com.read.api.domain.enums.UrlAccessRuleTypeEnum;
import com.read.api.domain.model.*;
import com.read.api.support.TestTokens;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class ReadAccessTest extends BaseIntegrationTest {

    UserModel owner;
    UrlModel url;
    UrlAccessRuleModel accessRule;
    UrlRedirectRuleModel redirectRule;
    UrlTagModel tag;

    @BeforeEach
    void setUp() {
        owner = createUserWithRoles("USER");
        url = createUrl();
        url.setUserId(owner.getId());
        urlRepository.save(url);
        accessRule = createUrlAccessRule();
        accessRule.setUrlId(url.getId());
        urlAccessRuleRepository.save(accessRule);
        redirectRule = createUrlRedirectRule();
        redirectRule.setUrlId(url.getId());
        urlRedirectRuleRepository.save(redirectRule);
        tag = createUrlTag();
        tag.setUserId(owner.getId());
        urlTagRepository.save(tag);
    }

    @Test
    void shouldReadByIdOnlyWhatIsYours() throws Exception {
        for (String path : List.of("/v1/url/" + url.getId(), "/v1/url-access-rule/" + accessRule.getId(),
                "/v1/url-redirect-rule/" + redirectRule.getId(), "/v1/url-tag/" + tag.getId(), "/v1/user/" + owner.getId())) {
            as(owner, path).andExpect(status().isOk());
            as(createUserWithRoles("USER"), path).andExpect(status().isForbidden());
            as(createUserWithRoles("ADMIN"), path).andExpect(status().isOk());
            mockMvc.perform(get(path)).andExpect(status().isUnauthorized());
        }
    }

    @Test
    void shouldListOnlyWhatIsYoursWhateverTheFilterSays() throws Exception {
        UserModel other = createUserWithRoles("USER");
        for (String path : List.of("/v1/url", "/v1/url-access-rule", "/v1/url-redirect-rule", "/v1/url-tag")) {
            as(owner, path).andExpect(status().isOk()).andExpect(jsonPath("$.content", hasSize(1)));
            as(other, path + "?userId=" + owner.getId() + "&ownerId=" + owner.getId())
                    .andExpect(status().isOk()).andExpect(jsonPath("$.content", empty()));
        }
        as(other, "/v1/url-access-rule?urlId=" + url.getId()).andExpect(jsonPath("$.content", empty()));
    }

    @Test
    void shouldNotTellAnotherUserThatTagExists() throws Exception {
        as(owner, "/v1/url-tag/name-exists?name=" + tag.getName()).andExpect(jsonPath("$.data").value(true));
        as(createUserWithRoles("USER"), "/v1/url-tag/name-exists?name=" + tag.getName()).andExpect(jsonPath("$.data").value(false));
    }

    @Test
    void shouldReserveUsersAndDeadLettersForAdministrators() throws Exception {
        long letter = createDeadLetterEvent().getId();
        for (String path : List.of("/v1/user", "/v1/dead-letter-event", "/v1/dead-letter-event/" + letter)) {
            as(owner, path).andExpect(status().isForbidden());
            as(createUserWithRoles("SUPER_ADMIN"), path).andExpect(status().isOk());
        }
        mockMvc.perform(post("/v1/dead-letter-event/" + letter + "/retry")
                .header("Authorization", "Bearer " + TestTokens.access(owner))).andExpect(status().isForbidden());
    }

    @Test
    void shouldNeverShowPasswords() throws Exception {
        accessRule.setType(UrlAccessRuleTypeEnum.PASSWORD);
        urlAccessRuleRepository.save(accessRule);

        as(owner, "/v1/url/" + url.getId())
                .andExpect(jsonPath("$.data.passwordHash").doesNotExist())
                .andExpect(jsonPath("$.data.passwordProtected").value(true));
        as(owner, "/v1/url-access-rule/" + accessRule.getId()).andExpect(jsonPath("$.data.ruleValue").value(nullValue()));
        as(owner, "/v1/url?orderBy=PASSWORD_HASH").andExpect(status().isBadRequest());
    }

    @Test
    void shouldAcceptOnlyValidAccessTokens() throws Exception {
        String secret = "test-only-secret-test-only-secret-test-only-secret-test-only-secret";
        String path = "/v1/url/" + url.getId();
        for (String token : List.of(
                TestTokens.token(owner, "refresh", Duration.ofHours(1), secret),
                TestTokens.token(owner, "access", Duration.ofHours(-1), secret),
                TestTokens.token(owner, "access", Duration.ofHours(1), secret.toUpperCase()),
                "not-a-token")) {
            mockMvc.perform(get(path).header("Authorization", "Bearer " + token)).andExpect(status().isUnauthorized());
        }
    }

    @Test
    void shouldApplyBlockAndRoleLossImmediately() throws Exception {
        UserModel admin = createUserWithRoles("ADMIN");
        as(admin, "/v1/user").andExpect(status().isOk());

        userRepository.removeRole(admin.getId(), "ADMIN");
        as(admin, "/v1/user").andExpect(status().isForbidden());

        owner.setBlockedAt(LocalDateTime.now().plusHours(1));
        userRepository.save(owner);
        as(owner, "/v1/url").andExpect(status().isUnauthorized());

        owner.setBlockedAt(LocalDateTime.now().minusHours(1));
        userRepository.save(owner);
        as(owner, "/v1/url").andExpect(status().isOk());
    }

    private ResultActions as(UserModel user, String path) throws Exception {
        return mockMvc.perform(get(path)
                .header("X-Idempotency-Key", "k")
                .header("Authorization", "Bearer " + TestTokens.access(user)));
    }
}

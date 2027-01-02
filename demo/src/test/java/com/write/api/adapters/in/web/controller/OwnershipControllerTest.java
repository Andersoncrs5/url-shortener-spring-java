package com.write.api.adapters.in.web.controller;

import com.write.api.adapters.in.web.controller.util.classes.UserTest;
import com.write.api.application.dto.url.UrlResponseDTO;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * One user can never change what belongs to another.
 */
public class OwnershipControllerTest extends BaseControllerTest {

    @Test
    void shouldDenyEveryWriteOfAnotherUser() throws Exception {
        UserTest owner = helper.createNewUser();
        UrlResponseDTO url = helper.createUrl(owner, null);
        var accessRule = helper.addAccessRuleToUrl(url, owner);
        var redirectRule = helper.createUrlRedirectRule(owner, url);
        var tag = helper.createUrlTag(owner);
        var link = helper.createLinkTagToUrl(owner, url, tag);

        String intruder = helper.createNewUser().tokens().token();

        perform(patch("/v1/url/" + url.id()), intruder, "{\"title\":\"x\"}", 403);
        perform(delete("/v1/url/" + url.id()), intruder, null, 403);
        perform(delete("/v1/url/" + url.id() + "/force"), intruder, null, 403);
        perform(get("/v1/url/" + url.id() + "/qr-code"), intruder, null, 403);

        perform(patch("/v1/url-access-rule/" + accessRule.id()), intruder, "{\"active\":false}", 403);
        perform(delete("/v1/url-access-rule/" + accessRule.id()), intruder, null, 403);

        perform(post("/v1/url-redirect-rule"), intruder,
                "{\"urlId\":%d,\"matchType\":\"ANY\",\"redirectUrl\":\"https://evil.com\"}".formatted(url.id()), 403);
        perform(patch("/v1/url-redirect-rule/" + redirectRule.id()), intruder, "{\"redirectUrl\":\"https://evil.com\"}", 403);
        perform(delete("/v1/url-redirect-rule/" + redirectRule.id()), intruder, null, 403);

        perform(patch("/v1/url-tag-link/" + link.id()), intruder, "{\"note\":\"x\"}", 403);
        perform(delete("/v1/url-tag-link/" + link.id()), intruder, null, 403);
        perform(delete("/v1/url-tag/" + tag.id()), intruder, null, 403);

        // An admin can, and the resources are still there
        String admin = helper.loginSuperAdm().token();
        perform(delete("/v1/url-tag-link/" + link.id()), admin, null, 200);
        perform(delete("/v1/url-access-rule/" + accessRule.id()), admin, null, 200);
        perform(delete("/v1/url-redirect-rule/" + redirectRule.id()), admin, null, 200);
        perform(delete("/v1/url/" + url.id()), admin, null, 200);
    }

    private void perform(
            MockHttpServletRequestBuilder request,
            String token,
            String body,
            int expectedStatus
    ) throws Exception {
        request.header("Authorization", "Bearer " + token).header("X-Idempotency-Key", UUID.randomUUID());

        if (body != null) request.contentType(MediaType.APPLICATION_JSON).content(body);

        mockMvc.perform(request).andExpect(status().is(expectedStatus));
    }
}

package com.write.api.adapters.in.web.controller.security;

import com.write.api.adapters.in.web.controller.BaseControllerTest;
import com.write.api.adapters.in.web.controller.util.classes.UserTest;
import com.write.api.application.dto.auth.AuthTokenResponseDTO;
import com.write.api.application.dto.url.UrlResponseDTO;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** RBAC: o dono mexe no que é dele; ADMIN e SUPER_ADMIN mexem em tudo; os demais recebem 403. */
class ResourceOwnershipTest extends BaseControllerTest {

    private ResultActions send(MockHttpServletRequestBuilder request, String token, String body) throws Exception {
        request.header("Authorization", "Bearer " + token)
                .header("X-Idempotency-Key", UUID.randomUUID().toString());
        if (body != null) request.contentType(MediaType.APPLICATION_JSON).content(body);
        return mockMvc.perform(request);
    }

    @Test
    void shouldForbidAnotherUserFromChangingUrl() throws Exception {
        UserTest owner = helper.createNewUser();
        String stranger = helper.createNewUser().tokens().token();
        UrlResponseDTO url = helper.createUrl(owner, null);

        send(patch("/v1/url/" + url.id()), stranger, "{\"title\":\"hacked\"}").andExpect(status().isForbidden());
        send(delete("/v1/url/" + url.id()), stranger, null).andExpect(status().isForbidden());
        send(delete("/v1/url/" + url.id() + "/force"), stranger, null).andExpect(status().isForbidden());

        send(patch("/v1/url/" + url.id()), owner.tokens().token(), "{\"title\":\"mine\"}").andExpect(status().isOk());
    }

    @Test
    void shouldForbidAnotherUserFromCreatingRulesOnUrl() throws Exception {
        UrlResponseDTO url = helper.createUrl(helper.createNewUser(), null);
        String stranger = helper.createNewUser().tokens().token();

        send(post("/v1/url-access-rule"), stranger,
                "{\"urlId\":\"" + url.id() + "\",\"type\":\"MAX_CLICKS\",\"ruleValue\":\"1\"}")
                .andExpect(status().isForbidden());
        send(post("/v1/url-redirect-rule"), stranger,
                "{\"urlId\":\"" + url.id() + "\",\"matchType\":\"ANY\",\"redirectUrl\":\"https://evil.example\"}")
                .andExpect(status().isForbidden());
    }

    @Test
    void shouldForbidAnotherUserFromChangingRules() throws Exception {
        UserTest owner = helper.createNewUser();
        String stranger = helper.createNewUser().tokens().token();
        UrlResponseDTO url = helper.createUrl(owner, null);
        var access = helper.addAccessRuleToUrl(url, owner);
        var redirect = helper.createUrlRedirectRule(owner, url);

        send(patch("/v1/url-access-rule/" + access.id()), stranger, "{\"active\":false}").andExpect(status().isForbidden());
        send(delete("/v1/url-access-rule/" + access.id()), stranger, null).andExpect(status().isForbidden());
        send(patch("/v1/url-redirect-rule/" + redirect.id()), stranger, "{\"active\":false}").andExpect(status().isForbidden());
        send(delete("/v1/url-redirect-rule/" + redirect.id()), stranger, null).andExpect(status().isForbidden());

        send(delete("/v1/url-access-rule/" + access.id()), owner.tokens().token(), null).andExpect(status().isOk());
    }

    @Test
    void shouldForbidAnotherUserFromUsingTags() throws Exception {
        UserTest owner = helper.createNewUser();
        UserTest stranger = helper.createNewUser();
        UrlResponseDTO url = helper.createUrl(owner, null);
        var tag = helper.createUrlTag(owner);
        var link = helper.createLinkTagToUrl(owner, url, tag);
        UrlResponseDTO strangerUrl = helper.createUrl(stranger, null);
        String token = stranger.tokens().token();

        send(patch("/v1/url-tag/" + tag.id()), token, "{\"description\":\"x\"}").andExpect(status().isForbidden());
        send(delete("/v1/url-tag/" + tag.id()), token, null).andExpect(status().isForbidden());
        send(patch("/v1/url-tag-link/" + link.id()), token, "{\"note\":\"x\"}").andExpect(status().isForbidden());
        send(delete("/v1/url-tag-link/" + link.id()), token, null).andExpect(status().isForbidden());
        send(post("/v1/url-tag-link"), token,
                "{\"urlId\":\"" + strangerUrl.id() + "\",\"tagId\":\"" + tag.id() + "\",\"primaryTag\":false}")
                .andExpect(status().isForbidden());
    }

    @Test
    void shouldAllowAdministratorOnAnyUrl() throws Exception {
        UrlResponseDTO url = helper.createUrl(helper.createNewUser(), null);
        AuthTokenResponseDTO superAdmin = helper.loginSuperAdm();
        UserTest admin = helper.createNewUser();
        helper.addRoleAdmToUser(superAdmin, admin);

        send(patch("/v1/url/" + url.id()), admin.tokens().token(), "{\"status\":\"DISABLED\"}").andExpect(status().isOk());
        send(delete("/v1/url/" + url.id()), superAdmin.token(), null).andExpect(status().isOk());
    }

    @Test
    void shouldReserveAdministrationForAdministrators() throws Exception {
        String id = String.valueOf(idGen.nextId());
        String user = helper.createNewUser().tokens().token();

        send(post("/v1/api-key"), user, "{\"name\":\"key\",\"active\":true,\"ownerUserId\":\"" + id + "\"}").andExpect(status().isForbidden());
        send(delete("/v1/api-key/" + id), user, null).andExpect(status().isForbidden());
        send(post("/v1/user-role/add-role"), user, "{\"userId\":\"" + id + "\",\"roleId\":\"" + id + "\"}").andExpect(status().isForbidden());
        send(delete("/v1/user-role/remove-role/" + id), user, null).andExpect(status().isForbidden());
    }

    @Test
    void shouldKeepViewerReadOnly() throws Exception {
        UserTest user = helper.createNewUser();
        dsl.execute("update user_roles set role_id = (select id from roles where name = 'VIEWER') where user_id = "
                + user.tokens().user().id());

        send(post("/v1/url"), user.tokens().token(),
                "{\"originalUrl\":\"https://example.com\",\"accessType\":\"PUBLIC\"}").andExpect(status().isForbidden());
    }
}

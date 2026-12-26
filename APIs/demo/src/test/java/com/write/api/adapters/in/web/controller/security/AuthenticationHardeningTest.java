package com.write.api.adapters.in.web.controller.security;

import com.write.api.adapters.in.web.controller.BaseControllerTest;
import com.write.api.adapters.in.web.controller.util.classes.UserTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;

class AuthenticationHardeningTest extends BaseControllerTest {

    private MockHttpServletResponse send(MockHttpServletRequestBuilder request, String token, String key, String body) throws Exception {
        if (token != null) request.header("Authorization", "Bearer " + token);
        if (body != null) request.contentType(MediaType.APPLICATION_JSON).content(body);
        return mockMvc.perform(request.header("X-Idempotency-Key", key)).andReturn().getResponse();
    }

    private String key() {
        return UUID.randomUUID().toString();
    }

    private String refreshBody(String token) {
        return "{\"refreshToken\":\"" + token + "\"}";
    }

    @Test
    void shouldNeverExposeInternalUserFields() throws Exception {
        String id = key();
        String body = send(post("/v1/auth/register"), null, id,
                "{\"name\":\"n" + id + "\",\"email\":\"" + id + "@x.com\",\"password\":\"Senha1234\"}").getContentAsString();

        assertThat(body).contains("\"refreshToken\"").contains("\"USER\"")
                .doesNotContain("passwordHash", "attemptsLoginFailed", "blockedAt");
    }

    @Test
    void shouldStoreOnlyRefreshTokenHash() {
        UserTest user = helper.createNewUser();

        String stored = dsl.fetchOne("select refresh_token from users where id = " + user.tokens().user().id()).get(0, String.class);

        assertThat(stored).hasSize(64).isNotEqualTo(user.tokens().refreshToken());
    }

    @Test
    void shouldRejectRefreshTokenAsAccessToken() throws Exception {
        String refresh = helper.createNewUser().tokens().refreshToken();

        assertThat(send(post("/v1/url"), refresh, key(),
                "{\"originalUrl\":\"https://example.com\",\"accessType\":\"PUBLIC\"}").getStatus()).isEqualTo(401);
    }

    @Test
    void shouldRefreshWithoutAccessTokenAndRotate() throws Exception {
        UserTest user = helper.createNewUser();
        String first = user.tokens().refreshToken();

        assertThat(send(post("/v1/auth/refresh-token"), null, key(), refreshBody(first)).getStatus()).isEqualTo(200);
        assertThat(send(post("/v1/auth/refresh-token"), null, key(), refreshBody(first)).getStatus()).isEqualTo(401);
        assertThat(send(post("/v1/auth/refresh-token"), null, key(), refreshBody(user.tokens().token())).getStatus()).isEqualTo(401);
    }

    @Test
    void shouldBlockUserAfterThreeWrongPasswords() throws Exception {
        UserTest user = helper.createNewUser();
        String wrong = "{\"email\":\"" + user.dto().email() + "\",\"password\":\"errada123\"}";

        assertThat(send(post("/v1/auth/login"), null, key(), wrong).getStatus()).isEqualTo(401);
        assertThat(send(post("/v1/auth/login"), null, key(), wrong).getStatus()).isEqualTo(401);
        assertThat(send(post("/v1/auth/login"), null, key(), wrong).getStatus()).isEqualTo(423);
        assertThat(send(post("/v1/auth/login"), null, key(),
                "{\"email\":\"" + user.dto().email() + "\",\"password\":\"" + user.dto().password() + "\"}").getStatus()).isEqualTo(423);
    }

    @Test
    void shouldCreateOnlyOneUrlForSameIdempotencyKey() throws Exception {
        UserTest user = helper.createNewUser();
        String key = key();
        String body = "{\"originalUrl\":\"https://example.com/one\",\"accessType\":\"PUBLIC\"}";

        assertThat(send(post("/v1/url"), user.tokens().token(), key, body).getStatus()).isEqualTo(201);
        assertThat(send(post("/v1/url"), user.tokens().token(), key, body).getStatus()).isEqualTo(409);
        assertThat(dsl.fetchCount(dsl.selectFrom("urls").where("user_id = " + user.tokens().user().id()))).isEqualTo(1);
    }

    @Test
    void shouldReleaseIdempotencyKeyWhenRequestFails() throws Exception {
        UserTest user = helper.createNewUser();
        String key = key();

        assertThat(send(delete("/v1/url/" + idGen.nextId()), user.tokens().token(), key, null).getStatus()).isEqualTo(404);
        assertThat(send(delete("/v1/url/" + idGen.nextId()), user.tokens().token(), key, null).getStatus()).isEqualTo(404);
    }

    @ParameterizedTest
    @ValueSource(strings = {"javascript:alert(1)", "data:text/html,x", "file:///etc/passwd", "ftp://a.com/x",
            "//example.com", "https://", "https://user:pass@example.com", "not a url"})
    void shouldRejectUnsafeDestination(String destination) throws Exception {
        UserTest user = helper.createNewUser();

        assertThat(send(post("/v1/url"), user.tokens().token(), key(),
                "{\"originalUrl\":\"" + destination + "\",\"accessType\":\"PUBLIC\"}").getStatus()).isEqualTo(400);
    }

    @Test
    void shouldReturnClientErrorForMalformedJson() throws Exception {
        UserTest user = helper.createNewUser();
        var response = send(post("/v1/url"), user.tokens().token(), key(), "{broken");

        assertThat(response.getStatus()).isEqualTo(400);
        assertThat(response.getContentAsString()).doesNotContain("Exception", "com.fasterxml");
    }
}

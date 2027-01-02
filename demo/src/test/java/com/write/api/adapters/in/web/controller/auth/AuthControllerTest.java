package com.write.api.adapters.in.web.controller.auth;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import org.springframework.test.web.servlet.ResultActions;
import com.write.api.application.dto.auth.RefreshTokenDTO;
import com.fasterxml.jackson.core.type.TypeReference;
import com.write.api.adapters.in.web.controller.BaseControllerTest;
import com.write.api.adapters.in.web.controller.util.classes.UserTest;
import com.write.api.adapters.in.web.shared.response.ResponseHttp;
import com.write.api.application.dto.auth.AuthTokenResponseDTO;
import com.write.api.application.dto.user.CreateUserDTO;
import com.write.api.application.dto.user.LoginUserDTO;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MvcResult;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

public class AuthControllerTest extends BaseControllerTest {

    private final String URL = "/v1/auth/";

    @Test
    void shouldCreateNewUser() {
        this.helper.createNewUser();
    }

    @Test
    void shouldReturn409BecauseUserNameAlreadyExists() throws Exception {
        UserTest user = this.helper.createNewUser();

        var key = UUID.randomUUID();

        CreateUserDTO dto = new CreateUserDTO(
                user.dto().name(),
                "user" + key + "@gmail.com",
                "12345678"
        );

        MvcResult result = mockMvc.perform(post(URL + "/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("X-Idempotency-Key", key)
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isConflict())
                .andReturn();

        String registerJson = result.getResponse().getContentAsString();
        TypeReference<ResponseHttp<AuthTokenResponseDTO>> typeRef =
                new TypeReference<>() {};

        ResponseHttp<AuthTokenResponseDTO> response =
                objectMapper.readValue(registerJson, typeRef);

        assertThat(response.status()).isEqualTo(false);
        assertThat(response.message()).isNotBlank().containsIgnoringCase("Username already exists");
        assertThat(response.traceId()).isNotBlank().isEqualTo(key.toString());
        assertThat(response.data()).isNull();
    }

    @Test
    void shouldReturn409BecauseUserEmailAlreadyExists() throws Exception {
        UserTest user = this.helper.createNewUser();

        var key = UUID.randomUUID();

        CreateUserDTO dto = new CreateUserDTO(
                "user "+ key,
                user.dto().email(),
                "12345678"
        );

        MvcResult result = mockMvc.perform(post(URL + "/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("X-Idempotency-Key", key)
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isConflict())
                .andReturn();

        String registerJson = result.getResponse().getContentAsString();
        TypeReference<ResponseHttp<AuthTokenResponseDTO>> typeRef =
                new TypeReference<>() {};

        ResponseHttp<AuthTokenResponseDTO> response =
                objectMapper.readValue(registerJson, typeRef);

        assertThat(response.status()).isEqualTo(false);
        assertThat(response.message()).isNotBlank().containsIgnoringCase("email already exists");
        assertThat(response.traceId()).isNotBlank().isEqualTo(key.toString());
        assertThat(response.data()).isNull();
    }

    @Test
    void shouldSuccessMakeLogin() throws Exception {
        UserTest user = this.helper.createNewUser();

        var key = UUID.randomUUID();

        LoginUserDTO dto = new LoginUserDTO(
                user.dto().email(),
                "12345678"
        );

        MvcResult result = mockMvc.perform(post(URL + "/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("X-Idempotency-Key", key)
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isOk())
                .andReturn();

        String registerJson = result.getResponse().getContentAsString();
        TypeReference<ResponseHttp<AuthTokenResponseDTO>> typeRef =
                new TypeReference<>() {};

        ResponseHttp<AuthTokenResponseDTO> response =
                objectMapper.readValue(registerJson, typeRef);

        assertThat(response.status()).isEqualTo(true);
        assertThat(response.message()).isNotBlank();
        assertThat(response.traceId()).isNotBlank().isEqualTo(key.toString());
        assertThat(response.data()).isNotNull();
        assertThat(response.data().token()).isNotBlank();
        assertThat(response.data().refreshToken()).isNotBlank();
        assertThat(response.data().user().getId()).isEqualTo(user.tokens().user().getId());

    }

    @Test
    void shouldFailTheMakeLoginBecausePasswordWrong() throws Exception {
        UserTest user = this.helper.createNewUser();

        var key = UUID.randomUUID();

        LoginUserDTO dto = new LoginUserDTO(
                user.dto().email(),
                "12345678111"
        );

        MvcResult result = mockMvc.perform(post(URL + "/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("X-Idempotency-Key", key)
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isUnauthorized())
                .andReturn();

        String registerJson = result.getResponse().getContentAsString();
        TypeReference<ResponseHttp<AuthTokenResponseDTO>> typeRef =
                new TypeReference<>() {};

        ResponseHttp<AuthTokenResponseDTO> response =
                objectMapper.readValue(registerJson, typeRef);

        assertThat(response.status()).isEqualTo(false);
        assertThat(response.message()).isNotBlank();
        assertThat(response.traceId()).isNotBlank().isEqualTo(key.toString());
        assertThat(response.data()).isNull();
    }

    @Test
    void shouldFailTheMakeLoginBecauseEmailWrong() throws Exception {
        var key = UUID.randomUUID();

        LoginUserDTO dto = new LoginUserDTO(
                "user"+key+"@gmail.com",
                "1234567811122"
        );

        MvcResult result = mockMvc.perform(post(URL + "/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("X-Idempotency-Key", key)
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isUnauthorized())
                .andReturn();

        String registerJson = result.getResponse().getContentAsString();
        TypeReference<ResponseHttp<AuthTokenResponseDTO>> typeRef =
                new TypeReference<>() {};

        ResponseHttp<AuthTokenResponseDTO> response =
                objectMapper.readValue(registerJson, typeRef);

        assertThat(response.status()).isEqualTo(false);
        assertThat(response.message()).isNotBlank();
        assertThat(response.traceId()).isNotBlank().isEqualTo(key.toString());
        assertThat(response.data()).isNull();
    }

    @Test
    void shouldSuccessLogout() throws Exception {
        UserTest user = this.helper.createNewUser();

        var key = UUID.randomUUID();

        MvcResult result = mockMvc.perform(get(URL + "/logout")
                        .header("X-Idempotency-Key", key)
                        .header("Authorization", "Bearer " + user.tokens().token())
                ).andExpect(status().isOk())
                .andReturn();

        String registerJson = result.getResponse().getContentAsString();
        TypeReference<ResponseHttp<AuthTokenResponseDTO>> typeRef =
                new TypeReference<>() {};

        ResponseHttp<AuthTokenResponseDTO> response =
                objectMapper.readValue(registerJson, typeRef);

        assertThat(response.status()).isEqualTo(true);
        assertThat(response.message()).isNotBlank().containsIgnoringCase("success");
        assertThat(response.traceId()).isNotBlank().isEqualTo(key.toString());
        assertThat(response.data()).isNull();

    }

    @Test
    void shouldFailLogoutBecauseTokenIsMissed() throws Exception {
        var key = UUID.randomUUID();

        mockMvc.perform(get(URL + "/logout")
                        .header("X-Idempotency-Key", key)
                ).andExpect(status().isUnauthorized())
                .andReturn();

    }

    // LOGOUT

    @Test
    void shouldSuccessTheMakeRefreshToken() throws Exception {
        UserTest user = this.helper.createNewUser();
        var key = UUID.randomUUID();

        MvcResult result = mockMvc.perform(post(URL + "/refresh-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new RefreshTokenDTO(user.tokens().refreshToken())))
                        .header("X-Idempotency-Key", key)
                        .header("Authorization", "Bearer " + user.tokens().token())
                ).andExpect(status().isOk()).andReturn();

        String registerJson = result.getResponse().getContentAsString();
        TypeReference<ResponseHttp<AuthTokenResponseDTO>> typeRef =
                new TypeReference<>() {};

        ResponseHttp<AuthTokenResponseDTO> response =
                objectMapper.readValue(registerJson, typeRef);

        assertThat(response.status()).isEqualTo(true);
        assertThat(response.message()).isNotBlank();
        assertThat(response.traceId()).isNotBlank().isEqualTo(key.toString());
        assertThat(response.data()).isNotNull();
        assertThat(response.data().token()).isNotBlank();
        assertThat(response.data().refreshToken()).isNotBlank();
        assertThat(response.data().user().getId()).isEqualTo(user.tokens().user().getId());
    }

    @Test
    void shouldRefreshEvenWithoutTheAccessToken() throws Exception {
        UserTest user = this.helper.createNewUser();

        refresh(user.tokens().refreshToken())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.user.passwordHash").doesNotExist())
                .andExpect(jsonPath("$.data.user.refreshToken").doesNotExist());

        // It was replaced by the new one
        refresh(user.tokens().refreshToken()).andExpect(status().isNotFound());
    }

    @Test
    void shouldNotAcceptOneTypeOfTokenAsTheOther() throws Exception {
        UserTest user = this.helper.createNewUser();

        refresh(user.tokens().token()).andExpect(status().isUnauthorized());

        mockMvc.perform(post(URL + "/logout")
                .header("X-Idempotency-Key", UUID.randomUUID())
                .header("Authorization", "Bearer " + user.tokens().refreshToken())
        ).andExpect(status().isUnauthorized());
    }

    @Test
    void shouldBlockTheUserAfterThreeWrongPasswords() throws Exception {
        UserTest user = this.helper.createNewUser();

        login(user.dto().email(), "wrong-password").andExpect(status().isUnauthorized());
        login(user.dto().email(), "wrong-password").andExpect(status().isUnauthorized());
        login(user.dto().email(), "wrong-password").andExpect(status().isLocked());

        login(user.dto().email(), "12345678").andExpect(status().isLocked());
    }

    private ResultActions refresh(String token) throws Exception {
        return mockMvc.perform(post(URL + "/refresh-token")
                .contentType(MediaType.APPLICATION_JSON)
                .header("X-Idempotency-Key", UUID.randomUUID())
                .content(objectMapper.writeValueAsString(new RefreshTokenDTO(token))));
    }

    private ResultActions login(String email, String password) throws Exception {
        return mockMvc.perform(post(URL + "/login")
                .contentType(MediaType.APPLICATION_JSON)
                .header("X-Idempotency-Key", UUID.randomUUID())
                .content(objectMapper.writeValueAsString(new LoginUserDTO(email, password))));
    }

}

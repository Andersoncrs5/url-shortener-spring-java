package com.write.api.adapters.in.web.controller.url;

import com.google.zxing.BinaryBitmap;
import com.google.zxing.client.j2se.BufferedImageLuminanceSource;
import com.google.zxing.common.HybridBinarizer;
import com.google.zxing.qrcode.QRCodeReader;
import com.write.api.adapters.in.web.controller.BaseControllerTest;
import com.write.api.adapters.in.web.controller.util.classes.UserTest;
import com.write.api.application.dto.url.UrlResponseDTO;
import com.write.api.ports.out.repository.IUrlAccessRuleRepository;
import com.write.api.ports.out.repository.IUrlRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.ResultActions;

import javax.imageio.ImageIO;
import java.io.ByteArrayInputStream;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

public class UrlFeaturesControllerTest extends BaseControllerTest {

    @Autowired private IUrlRepository urlRepository;
    @Autowired private IUrlAccessRuleRepository ruleRepository;
    @Autowired private PasswordEncoder passwordEncoder;

    @Test
    void shouldCreateUrlWithCustomAlias() throws Exception {
        UserTest user = helper.createNewUser();
        String alias = "my_promo-" + UUID.randomUUID().toString().substring(0, 8);

        create(user, Map.of("originalUrl", "https://example.com", "accessType", "PUBLIC", "customAlias", alias))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.shortCode").value(alias))
                .andExpect(jsonPath("$.data.customAlias").value(true));

        create(user, Map.of("originalUrl", "https://example.com", "accessType", "PUBLIC", "customAlias", alias))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Short code " + alias + " already exists"));
    }

    @Test
    void shouldGenerateTheCodeWhenAliasIsAbsent() throws Exception {
        create(helper.createNewUser(), Map.of("originalUrl", "https://example.com", "accessType", "PUBLIC"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.shortCode").isNotEmpty())
                .andExpect(jsonPath("$.data.customAlias").value(false));
    }

    @Test
    void shouldRefuseInvalidOrReservedAlias() throws Exception {
        UserTest user = helper.createNewUser();

        for (String alias : new String[]{"abc", "with space", "a/b/c/d", "a".repeat(21), ""}) {
            create(user, Map.of("originalUrl", "https://example.com", "accessType", "PUBLIC", "customAlias", alias))
                    .andExpect(status().isBadRequest());
        }

        create(user, Map.of("originalUrl", "https://example.com", "accessType", "PUBLIC", "customAlias", "Admin"))
                .andExpect(status().isConflict());
    }

    @ParameterizedTest
    @ValueSource(strings = {"javascript:alert(1)", "ftp://example.com/a", "http://localhost:8080", "http://169.254.169.254/latest", "http://dragonfly:6379"})
    void shouldRefuseUrlThatIsNotPublic(String url) throws Exception {
        create(helper.createNewUser(), Map.of("originalUrl", url, "accessType", "PUBLIC"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldGenerateAQrCodeThatOpensTheShortUrl() throws Exception {
        UserTest user = helper.createNewUser();
        UrlResponseDTO url = helper.createUrl(user, null);

        for (String format : new String[]{"PNG", "JPG"}) {
            byte[] image = qrCode(user, url, "format=" + format + "&size=400&foregroundColor=%23112233")
                    .andExpect(status().isOk())
                    .andExpect(content().contentType(format.equals("PNG") ? "image/png" : "image/jpeg"))
                    .andReturn().getResponse().getContentAsByteArray();

            var picture = ImageIO.read(new ByteArrayInputStream(image));
            assertThat(picture.getWidth()).isEqualTo(400);

            String text = new QRCodeReader().decode(
                    new BinaryBitmap(new HybridBinarizer(new BufferedImageLuminanceSource(picture)))
            ).getText();

            assertThat(text).isEqualTo("http://localhost:8888/v1/url/r/" + url.shortCode());
        }

        qrCode(user, url, "format=SVG")
                .andExpect(status().isOk())
                .andExpect(content().contentType("image/svg+xml"))
                .andExpect(content().string(containsString("<path fill=\"#000000\" d=\"M")));
    }

    @Test
    void shouldValidateTheQrCodeParams() throws Exception {
        UserTest user = helper.createNewUser();
        UrlResponseDTO url = helper.createUrl(user, null);

        for (String query : new String[]{"size=99", "size=2001", "foregroundColor=red", "format=WEBP", "format=GIF", "foregroundColor=%23FFFFFF"}) {
            qrCode(user, url, query).andExpect(status().isBadRequest());
        }
    }

    @Test
    void shouldStoreOnlyTheHashOfThePasswordRule() throws Exception {
        UserTest user = helper.createNewUser();
        UrlResponseDTO url = helper.createUrl(user, null);

        String json = mockMvc.perform(post("/v1/url-access-rule")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("X-Idempotency-Key", UUID.randomUUID())
                        .header("Authorization", "Bearer " + user.tokens().token())
                        .content(objectMapper.writeValueAsString(
                                Map.of("urlId", url.id(), "type", "PASSWORD", "ruleValue", "my-secret")
                        )))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.ruleValue").value("********"))
                .andReturn().getResponse().getContentAsString();

        Long id = objectMapper.readTree(json).at("/data/id").asLong();
        String saved = ruleRepository.findById(id).orElseThrow().getRuleValue();

        assertThat(passwordEncoder.matches("my-secret", saved)).isTrue();
    }

    @Test
    void shouldFillOnlyTheMissingMetadata() throws Exception {
        UserTest user = helper.createNewUser();
        UrlResponseDTO complete = helper.createUrl(user, null);

        urlRepository.fillMissingMetadata(complete.id(), "Other", "https://other.com/icon.png");

        assertThat(urlRepository.findById(complete.id()).orElseThrow().getTitle()).isEqualTo("My title");

        String json = create(user, Map.of("originalUrl", "https://example.com", "accessType", "PUBLIC", "title", "Mine"))
                .andReturn().getResponse().getContentAsString();
        Long id = objectMapper.readTree(json).at("/data/id").asLong();

        urlRepository.fillMissingMetadata(id, "Other", "https://other.com/icon.png");

        var url = urlRepository.findById(id).orElseThrow();
        assertThat(url.getTitle()).isEqualTo("Mine");
        assertThat(url.getFaviconUrl()).isEqualTo("https://other.com/icon.png");
    }

    private ResultActions create(UserTest user, Map<String, Object> body) throws Exception {
        return mockMvc.perform(post("/v1/url")
                .contentType(MediaType.APPLICATION_JSON)
                .header("X-Idempotency-Key", UUID.randomUUID())
                .header("Authorization", "Bearer " + user.tokens().token())
                .content(objectMapper.writeValueAsString(body)));
    }

    private ResultActions qrCode(UserTest user, UrlResponseDTO url, String query) throws Exception {
        return mockMvc.perform(get(java.net.URI.create("/v1/url/" + url.id() + "/qr-code?" + query))
                .header("Authorization", "Bearer " + user.tokens().token()));
    }
}

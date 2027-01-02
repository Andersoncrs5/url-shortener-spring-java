package com.read.api.utils.http;

import com.read.api.infrastructure.properties.HttpProperties;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ClientIpResolverTest {

    @Test
    void should_ignore_the_header_when_it_does_not_come_from_a_trusted_proxy() {
        assertThat(resolve(List.of(), "200.1.1.1", "8.8.8.8")).isEqualTo("200.1.1.1");
        assertThat(resolve(List.of("10.0.0.0/8"), "200.1.1.1", "8.8.8.8")).isEqualTo("200.1.1.1");
    }

    @Test
    void should_use_the_last_address_that_is_not_a_trusted_proxy() {
        // "1.1.1.1" was written by the client
        assertThat(resolve(List.of("10.0.0.0/8"), "10.0.0.1", "1.1.1.1, 200.1.1.1, 10.0.0.2")).isEqualTo("200.1.1.1");
    }

    @Test
    void should_ignore_an_invalid_address() {
        assertThat(resolve(List.of("10.0.0.0/8"), "10.0.0.1", "unknown")).isEqualTo("10.0.0.1");
    }

    private String resolve(List<String> proxies, String remote, String header) {
        HttpProperties properties = new HttpProperties();
        properties.setTrustedProxies(proxies);

        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr(remote);
        request.addHeader("X-Forwarded-For", header);

        return new ClientIpResolver(properties).resolve(request);
    }
}

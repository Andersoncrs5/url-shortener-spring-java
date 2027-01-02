package com.write.api.shared.utils;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

class PublicUrlUtilsTest {

    @ParameterizedTest
    @ValueSource(strings = {
            "https://example.com", "http://example.com:8080/a?b=c#d", "HTTPS://Example.COM/", "https://8.8.8.8/",
            "https://ação.com.br/página", "https://my_host.example.com/", "https://[2606:4700::1111]/", "https://example.com./"
    })
    void shouldAcceptPublicUrls(String url) {
        assertThat(PublicUrlUtils.isPublicHttpUrl(url)).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "", "example.com", "//example.com", "javascript:alert(1)", "data:text/html,x", "file:///etc/passwd",
            "https://bank.com@evil.com", "http://localhost", "http://api.localhost", "http://mongodb:27017", "http://printer.local",
            "http://127.0.0.1", "http://127.1", "http://2130706433", "http://0x7f000001", "http://0x7f.0.0.1", "http://0177.0.0.1",
            "http://0.0.0.0", "http://10.0.0.1", "http://172.16.0.1", "http://192.168.0.1", "http://169.254.169.254", "http://100.64.0.1",
            "http://224.0.0.1", "http://255.255.255.255", "http://127.0.0.1.",
            "http://[::1]", "http://[::]", "http://[fe80::1]", "http://[fc00::1]", "http://[::ffff:127.0.0.1]",
            "http://[64:ff9b::7f00:1]", "http://[2002:7f00:1::]"
    })
    void shouldRefuseInternalOrNotHttpUrls(String url) {
        assertThat(PublicUrlUtils.isPublicHttpUrl(url)).isFalse();
    }
}

package com.read.api.utils.http;

import com.read.api.domain.enums.BrowserEnum;
import com.read.api.domain.enums.DeviceTypeEnum;
import com.read.api.domain.enums.OperatingSystemEnum;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

class UserAgentParserTest {

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36|WINDOWS|CHROME|DESKTOP",
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36 Edg/120.0.0.0|WINDOWS|EDGE|DESKTOP",
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36 OPR/106.0.0.0|WINDOWS|OPERA|DESKTOP",
            "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36|ANDROID|CHROME|MOBILE",
            "Mozilla/5.0 (Linux; Android 13; SM-X900) AppleWebKit/537.36 (KHTML, like Gecko) SamsungBrowser/23.0 Chrome/115.0.0.0 Safari/537.36|ANDROID|SAMSUNG_INTERNET|TABLET",
            "Mozilla/5.0 (iPhone; CPU iPhone OS 17_0 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/17.0 Mobile/15E148 Safari/604.1|IOS|SAFARI|MOBILE",
            "Mozilla/5.0 (iPad; CPU OS 12_2 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/12.1 Mobile/15E148 Safari/604.1|IPADOS|SAFARI|TABLET",
            "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/17.0 Safari/605.1.15|MACOS|SAFARI|DESKTOP",
            "Mozilla/5.0 (X11; Linux x86_64; rv:121.0) Gecko/20100101 Firefox/121.0|LINUX|FIREFOX|DESKTOP",
            "Mozilla/5.0 (compatible; Googlebot/2.1; +http://www.google.com/bot.html)|OTHER|BOT|BOT"
    })
    void should_parse_user_agent(String userAgent, OperatingSystemEnum os, BrowserEnum browser, DeviceTypeEnum device) {
        assertThat(UserAgentParser.parseOperatingSystem(userAgent)).isEqualTo(os);
        assertThat(UserAgentParser.parseBrowser(userAgent)).isEqualTo(browser);
        assertThat(UserAgentParser.parseDevice(userAgent)).isEqualTo(device);
    }

    @Test
    void should_return_null_when_it_is_missing() {
        assertThat(UserAgentParser.parseOperatingSystem(null)).isNull();
        assertThat(UserAgentParser.parseBrowser(" ")).isNull();
        assertThat(UserAgentParser.parseDevice(null)).isNull();
    }
}

package com.read.api.domain.redirect;

import com.read.api.domain.enums.BrowserEnum;
import com.read.api.domain.enums.ContinentEnum;
import com.read.api.domain.enums.OperatingSystemEnum;
import java.util.Locale;

/** Quem está abrindo o link. Campo nulo quer dizer desconhecido. */
public record Visitor(
        String ip,
        String userAgent,
        String countryCode,
        String region,
        ContinentEnum continent,
        OperatingSystemEnum os,
        BrowserEnum browser,
        Long userId,
        boolean admin,
        String password
) {

    public boolean authenticated() {
        return userId != null;
    }

    boolean usesAgent(String text) {
        if (browser != null && browser.name().equalsIgnoreCase(text)) return true;
        return userAgent != null && userAgent.toLowerCase(Locale.ROOT).contains(text.toLowerCase(Locale.ROOT));
    }
}

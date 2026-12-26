package com.read.api.domain.redirect;

import com.read.api.domain.enums.BrowserEnum;
import com.read.api.domain.enums.OperatingSystemEnum;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.LinkedHashMap;

/** A ordem importa: Edge e Opera também dizem "Chrome", Android também diz "Linux" e iPhone também diz "Mac". */
public final class UserAgentParser {

    private static final Map<String, BrowserEnum> BROWSERS = new LinkedHashMap<>();
    private static final Map<String, OperatingSystemEnum> SYSTEMS = new LinkedHashMap<>();

    static {
        for (String bot : List.of("bot", "crawler", "spider", "slurp", "facebookexternalhit")) BROWSERS.put(bot, BrowserEnum.BOT);
        BROWSERS.put("edg", BrowserEnum.EDGE);
        BROWSERS.put("opr/", BrowserEnum.OPERA);
        BROWSERS.put("opera", BrowserEnum.OPERA);
        BROWSERS.put("vivaldi", BrowserEnum.VIVALDI);
        BROWSERS.put("brave", BrowserEnum.BRAVE);
        BROWSERS.put("samsungbrowser", BrowserEnum.SAMSUNG_INTERNET);
        BROWSERS.put("ucbrowser", BrowserEnum.UC_BROWSER);
        BROWSERS.put("chromium", BrowserEnum.CHROMIUM);
        BROWSERS.put("firefox", BrowserEnum.FIREFOX);
        BROWSERS.put("fxios", BrowserEnum.FIREFOX);
        BROWSERS.put("chrome", BrowserEnum.CHROME);
        BROWSERS.put("crios", BrowserEnum.CHROME);
        BROWSERS.put("safari", BrowserEnum.SAFARI);

        SYSTEMS.put("windows", OperatingSystemEnum.WINDOWS);
        SYSTEMS.put("android", OperatingSystemEnum.ANDROID);
        SYSTEMS.put("ipad", OperatingSystemEnum.IPADOS);
        SYSTEMS.put("iphone", OperatingSystemEnum.IOS);
        SYSTEMS.put("ipod", OperatingSystemEnum.IOS);
        SYSTEMS.put("cros", OperatingSystemEnum.CHROME_OS);
        SYSTEMS.put("mac os", OperatingSystemEnum.MACOS);
        SYSTEMS.put("macintosh", OperatingSystemEnum.MACOS);
        SYSTEMS.put("linux", OperatingSystemEnum.LINUX);
    }

    private UserAgentParser() {}

    public static BrowserEnum browser(String userAgent) {
        return find(BROWSERS, userAgent, BrowserEnum.OTHER);
    }

    public static OperatingSystemEnum os(String userAgent) {
        return find(SYSTEMS, userAgent, OperatingSystemEnum.OTHER);
    }

    private static <T> T find(Map<String, T> known, String userAgent, T other) {
        if (userAgent == null || userAgent.isBlank()) return null;
        String text = userAgent.toLowerCase(Locale.ROOT);
        return known.entrySet().stream()
                .filter(entry -> text.contains(entry.getKey()))
                .map(Map.Entry::getValue)
                .findFirst()
                .orElse(other);
    }
}

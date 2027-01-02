package com.read.api.utils.http;

import com.read.api.domain.enums.BrowserEnum;
import com.read.api.domain.enums.DeviceTypeEnum;
import com.read.api.domain.enums.OperatingSystemEnum;

import java.util.Arrays;
import java.util.Locale;

/**
 * The order of the checks matters: Android also says "Linux", iPhone also says "Mac OS X"
 * and almost every browser also says "Chrome" and "Safari".
 */
public final class UserAgentParser {

    private UserAgentParser() {}

    public static OperatingSystemEnum parseOperatingSystem(String userAgent) {
        if (isEmpty(userAgent)) return null;

        String ua = userAgent.toLowerCase(Locale.ROOT);

        if (contains(ua, "windows")) return OperatingSystemEnum.WINDOWS;
        if (contains(ua, "android")) return OperatingSystemEnum.ANDROID;
        if (contains(ua, "ipad")) return OperatingSystemEnum.IPADOS;
        if (contains(ua, "iphone", "ipod")) return OperatingSystemEnum.IOS;
        if (contains(ua, "apple tv", "appletv", "tvos")) return OperatingSystemEnum.TVOS;
        if (contains(ua, "watchos", "apple watch")) return OperatingSystemEnum.WATCHOS;
        if (contains(ua, "cros ")) return OperatingSystemEnum.CHROME_OS;
        if (contains(ua, "mac os", "macintosh")) return OperatingSystemEnum.MACOS;
        if (contains(ua, "linux", "x11")) return OperatingSystemEnum.LINUX;

        return OperatingSystemEnum.OTHER;
    }

    public static BrowserEnum parseBrowser(String userAgent) {
        if (isEmpty(userAgent)) return null;

        String ua = userAgent.toLowerCase(Locale.ROOT);

        if (isBot(ua)) return BrowserEnum.BOT;
        if (contains(ua, "edg/", "edge/", "edga/", "edgios/")) return BrowserEnum.EDGE;
        if (contains(ua, "opr/", "opera", "opios/", "opt/")) return BrowserEnum.OPERA;
        if (contains(ua, "samsungbrowser")) return BrowserEnum.SAMSUNG_INTERNET;
        if (contains(ua, "ucbrowser", "ucweb")) return BrowserEnum.UC_BROWSER;
        if (contains(ua, "vivaldi")) return BrowserEnum.VIVALDI;
        if (contains(ua, "brave")) return BrowserEnum.BRAVE;
        if (contains(ua, "firefox", "fxios")) return BrowserEnum.FIREFOX;
        if (contains(ua, "chromium")) return BrowserEnum.CHROMIUM;
        if (contains(ua, "chrome", "crios")) return BrowserEnum.CHROME;
        if (contains(ua, "safari")) return BrowserEnum.SAFARI;

        return BrowserEnum.OTHER;
    }

    public static DeviceTypeEnum parseDevice(String userAgent) {
        if (isEmpty(userAgent)) return null;

        String ua = userAgent.toLowerCase(Locale.ROOT);

        if (isBot(ua)) return DeviceTypeEnum.BOT;
        if (contains(ua, "ipad", "tablet")) return DeviceTypeEnum.TABLET;
        if (contains(ua, "iphone", "ipod", "mobile")) return DeviceTypeEnum.MOBILE;
        if (contains(ua, "android")) return DeviceTypeEnum.TABLET;
        if (contains(ua, "windows", "macintosh", "x11", "cros ", "linux")) return DeviceTypeEnum.DESKTOP;

        return DeviceTypeEnum.OTHER;
    }

    private static boolean isBot(String ua) {
        return contains(ua, "bot", "crawler", "spider", "slurp", "facebookexternalhit", "curl/", "wget/", "headless")
                && !contains(ua, "cubot");
    }

    private static boolean isEmpty(String userAgent) {
        return userAgent == null || userAgent.isBlank();
    }

    private static boolean contains(String ua, String... tokens) {
        return Arrays.stream(tokens).anyMatch(ua::contains);
    }
}

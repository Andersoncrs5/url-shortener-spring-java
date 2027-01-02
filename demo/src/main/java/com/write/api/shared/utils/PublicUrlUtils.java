package com.write.api.shared.utils;

import com.google.common.net.InetAddresses;

import java.net.IDN;
import java.net.Inet4Address;
import java.net.Inet6Address;
import java.net.InetAddress;
import java.net.URI;
import java.net.URISyntaxException;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * Only http(s) urls that are not of the internal network are accepted.
 */
public final class PublicUrlUtils {

    private static final List<String> INTERNAL_DOMAINS = List.of(
            "localhost", "local", "internal", "intranet", "lan", "home", "corp", "localdomain"
    );

    private PublicUrlUtils() {}

    public static boolean isPublicHttpUrl(String url) {
        return findHost(url)
                .filter(PublicUrlUtils::isPublicHost)
                .isPresent();
    }

    public static boolean isPublic(InetAddress address) {
        if (
                address.isAnyLocalAddress()
                        || address.isLoopbackAddress()
                        || address.isLinkLocalAddress()
                        || address.isSiteLocalAddress()
                        || address.isMulticastAddress()
        ) return false;

        byte[] bytes = address.getAddress();

        if (address instanceof Inet4Address) return isPublicV4(bytes);

        return isPublicV6((Inet6Address) address, bytes);
    }

    private static Optional<String> findHost(String url) {
        if (url == null || url.isBlank()) return Optional.empty();

        try {
            URI uri = new URI(url.trim());
            String scheme = uri.getScheme();
            String authority = uri.getRawAuthority();

            boolean http = "http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme);

            // "https://bank.com@evil.com" only exists to deceive who reads it
            if (!http || authority == null || authority.contains("@")) return Optional.empty();

            String host = uri.getHost() != null
                    ? uri.getHost()
                    : authority.replaceFirst(":\\d*$", "");

            if (host.startsWith("[")) return Optional.of(host.substring(1, host.length() - 1));

            return Optional.of(IDN.toASCII(host).toLowerCase(Locale.ROOT));
        } catch (URISyntaxException | IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    private static boolean isPublicHost(String host) {
        if (host.endsWith(".")) host = host.substring(0, host.length() - 1);

        if (InetAddresses.isInetAddress(host)) return isPublic(InetAddresses.forString(host));

        // A name without dot is only solved in the internal network, like the ones of docker compose
        if (!host.matches("[a-z0-9_-]+(\\.[a-z0-9_-]+)+")) return false;

        String lastLabel = host.substring(host.lastIndexOf('.') + 1);

        // Other ways to write an IP that the browsers understand: 127.1, 0x7f.0.0.1, 0177.0.0.1
        if (lastLabel.matches("\\d+|0x[0-9a-f]*")) return false;

        return !INTERNAL_DOMAINS.contains(lastLabel);
    }

    private static boolean isPublicV4(byte[] bytes) {
        int first = bytes[0] & 0xFF;
        int second = bytes[1] & 0xFF;
        int third = bytes[2] & 0xFF;

        return first != 0
                && first < 240
                && !(first == 100 && second >= 64 && second <= 127)
                && !(first == 192 && second == 0 && (third == 0 || third == 2))
                && !(first == 192 && second == 88 && third == 99)
                && !(first == 198 && (second == 18 || second == 19))
                && !(first == 198 && second == 51 && third == 100)
                && !(first == 203 && second == 0 && third == 113);
    }

    private static boolean isPublicV6(Inet6Address address, byte[] bytes) {
        // Only 2000::/3 is global
        if ((bytes[0] & 0xE0) != 0x20) return false;

        boolean documentation = bytes[0] == 0x20 && bytes[1] == 0x01
                && (bytes[2] & 0xFF) == 0x0D && (bytes[3] & 0xFF) == 0xB8;

        if (documentation) return false;

        // 6to4 and Teredo have an IPv4 inside
        return !InetAddresses.hasEmbeddedIPv4ClientAddress(address)
                || isPublic(InetAddresses.getEmbeddedIPv4ClientAddress(address));
    }
}

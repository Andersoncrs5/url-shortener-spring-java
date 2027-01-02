package com.write.api.infrastructure.http;

import com.write.api.infrastructure.config.properties.HttpProperties;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.security.web.util.matcher.IpAddressMatcher;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * X-Forwarded-For can be written by anyone, so it is only used when the request came from a trusted proxy.
 */
@Component
public class ClientIpResolver {

    private static final String HEADER = "X-Forwarded-For";

    private final List<IpAddressMatcher> trustedProxies;

    public ClientIpResolver(HttpProperties properties) {
        this.trustedProxies = properties.getTrustedProxies()
                .stream()
                .filter(proxy -> !proxy.isBlank())
                .map(proxy -> new IpAddressMatcher(proxy.trim()))
                .toList();
    }

    public String resolve(HttpServletRequest request) {
        String client = request.getRemoteAddr();
        String header = request.getHeader(HEADER);

        if (header == null || header.isBlank() || !isTrusted(client)) return client;

        String[] hops = header.split(",");

        // From right to left: the first address that is not a known proxy is the client
        for (int i = hops.length - 1; i >= 0; i--) {
            String hop = hops[i].trim();

            if (!isAddress(hop)) return client;

            client = hop;

            if (!isTrusted(hop)) return client;
        }

        return client;
    }

    private boolean isTrusted(String address) {
        return trustedProxies.stream().anyMatch(proxy -> proxy.matches(address));
    }

    private boolean isAddress(String value) {
        try {
            new IpAddressMatcher(value);

            return !value.contains("/");
        } catch (IllegalArgumentException e) {
            return false;
        }
    }
}

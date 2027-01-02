package com.write.api.adapters.out.metadata;

import com.write.api.application.dto.url.UrlMetadataDTO;
import com.write.api.ports.out.metadata.UrlMetadataClient;
import com.write.api.shared.utils.PublicUrlUtils;
import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.apache.hc.client5.http.DnsResolver;
import org.apache.hc.client5.http.classic.methods.HttpGet;
import org.apache.hc.client5.http.config.ConnectionConfig;
import org.apache.hc.client5.http.config.RequestConfig;
import org.apache.hc.client5.http.impl.classic.CloseableHttpClient;
import org.apache.hc.client5.http.impl.classic.HttpClients;
import org.apache.hc.client5.http.impl.io.PoolingHttpClientConnectionManagerBuilder;
import org.apache.hc.core5.http.ClassicHttpResponse;
import org.apache.hc.core5.http.ContentType;
import org.apache.hc.core5.http.Header;
import org.apache.hc.core5.http.HttpEntity;
import org.apache.hc.core5.util.Timeout;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.springframework.stereotype.Component;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.time.Duration;
import java.util.Optional;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.Predicate;

/**
 * The url is chosen by the user, so this client can not be a way to reach the internal network (SSRF):
 * every redirect is validated again, and the address is validated when it is resolved for the connection.
 */
@Slf4j
@Component
public class HttpUrlMetadataClient implements UrlMetadataClient {

    private static final int MAX_REDIRECTS = 3;
    private static final int MAX_BYTES = 512 * 1024;
    private static final int MAX_TITLE = 255;
    private static final int MAX_FAVICON = 500;
    private static final Duration DEADLINE = Duration.ofSeconds(8);

    private final CloseableHttpClient client;
    private final Predicate<String> allowedUrl;
    private final ScheduledExecutorService timer = Executors.newSingleThreadScheduledExecutor(
            Thread.ofPlatform().daemon().name("url-metadata-timer").factory()
    );

    public HttpUrlMetadataClient() {
        this(new PublicDnsResolver(), HttpUrlMetadataClient::isAllowed);
    }

    HttpUrlMetadataClient(DnsResolver dnsResolver, Predicate<String> allowedUrl) {
        this.allowedUrl = allowedUrl;
        this.client = HttpClients.custom()
                .setConnectionManager(
                        PoolingHttpClientConnectionManagerBuilder.create()
                                .setDnsResolver(dnsResolver)
                                .setMaxConnPerRoute(4)
                                .setDefaultConnectionConfig(
                                        ConnectionConfig.custom()
                                                .setConnectTimeout(Timeout.ofSeconds(3))
                                                .setSocketTimeout(Timeout.ofSeconds(3))
                                                .build()
                                )
                                .build()
                )
                .setDefaultRequestConfig(
                        RequestConfig.custom()
                                .setConnectionRequestTimeout(Timeout.ofSeconds(3))
                                .setResponseTimeout(Timeout.ofSeconds(3))
                                .build()
                )
                .disableRedirectHandling()
                .disableCookieManagement()
                .disableAuthCaching()
                .disableAutomaticRetries()
                .setUserAgent("Mozilla/5.0 (compatible; UrlShortenerBot/1.0)")
                .build();
    }

    @Override
    public Optional<UrlMetadataDTO> fetch(String url) {
        long deadline = System.nanoTime() + DEADLINE.toNanos();

        try {
            String current = url;

            for (int i = 0; i <= MAX_REDIRECTS; i++) {
                if (!allowedUrl.test(current)) return Optional.empty();

                Page page = get(current, deadline - System.nanoTime());

                if (page.redirect() == null) return parse(page, current);

                current = URI.create(current).resolve(page.redirect()).toString();
            }
        } catch (Exception e) {
            log.debug("Metadata of {} not available: {}", url, e.toString());
        }

        return Optional.empty();
    }

    @PreDestroy
    public void close() throws IOException {
        timer.shutdownNow();
        client.close();
    }

    private Page get(String url, long remainingNanos) throws IOException {
        if (remainingNanos <= 0) throw new IOException("Deadline exceeded");

        HttpGet request = new HttpGet(URI.create(url));
        request.addHeader("Accept", "text/html,application/xhtml+xml");

        // The timeouts are per read: a site that sends one byte at a time would never reach them
        var abort = timer.schedule(request::cancel, remainingNanos, TimeUnit.NANOSECONDS);

        try {
            return client.execute(request, this::read);
        } finally {
            abort.cancel(false);
        }
    }

    private Page read(ClassicHttpResponse response) throws IOException {
        int status = response.getCode();
        Header location = response.getFirstHeader("Location");

        if (status >= 300 && status < 400 && location != null) {
            return new Page(location.getValue(), null, null);
        }

        HttpEntity entity = response.getEntity();

        if (status != 200 || entity == null) return Page.EMPTY;

        ContentType type = ContentType.parseLenient(entity.getContentType());

        if (type == null || !type.getMimeType().matches("(?i)text/html|application/xhtml\\+xml")) return Page.EMPTY;

        return new Page(
                null,
                readLimited(entity.getContent()),
                type.getCharset() == null ? null : type.getCharset().name()
        );
    }

    /**
     * The title and the icon are in the head, so the rest of a big page is discarded.
     */
    private byte[] readLimited(InputStream content) throws IOException {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        int read;

        while (output.size() < MAX_BYTES && (read = content.read(buffer)) != -1) {
            output.write(buffer, 0, Math.min(read, MAX_BYTES - output.size()));
        }

        return output.toByteArray();
    }

    private Optional<UrlMetadataDTO> parse(Page page, String url) throws IOException {
        if (page.content() == null) return Optional.empty();

        Document document = Jsoup.parse(new ByteArrayInputStream(page.content()), page.charset(), url);

        return Optional.of(new UrlMetadataDTO(findTitle(document), findFavicon(document, url)));
    }

    private String findTitle(Document document) {
        String title = document.title();

        if (title.isBlank()) title = document.select("meta[property=og:title]").attr("content");

        title = title.strip();

        if (title.isEmpty()) return null;

        return title.codePointCount(0, title.length()) <= MAX_TITLE
                ? title
                : title.substring(0, title.offsetByCodePoints(0, MAX_TITLE));
    }

    private String findFavicon(Document document, String url) {
        Element link = document.selectFirst("link[rel~=(?i)^(shortcut )?icon$][href]");

        // Default address when the page does not inform it
        String favicon = link != null
                ? link.absUrl("href")
                : URI.create(url).resolve("/favicon.ico").toString();

        return favicon.length() <= MAX_FAVICON && allowedUrl.test(favicon) ? favicon : null;
    }

    private static boolean isAllowed(String url) {
        if (!PublicUrlUtils.isPublicHttpUrl(url)) return false;

        // Other ports would allow to scan services
        int port = URI.create(url).getPort();

        return port == -1 || port == 80 || port == 443;
    }

    private record Page(String redirect, byte[] content, String charset) {
        private static final Page EMPTY = new Page(null, null, null);
    }
}

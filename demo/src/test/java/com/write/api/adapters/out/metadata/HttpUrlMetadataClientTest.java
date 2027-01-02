package com.write.api.adapters.out.metadata;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import com.write.api.application.dto.url.UrlMetadataDTO;
import org.apache.hc.client5.http.SystemDefaultDnsResolver;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.UnknownHostException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertTimeout;

class HttpUrlMetadataClientTest {

    private HttpServer server;
    private String base;

    // Accepts the local server of the test, everything else is the same
    private final HttpUrlMetadataClient client =
            new HttpUrlMetadataClient(SystemDefaultDnsResolver.INSTANCE, url -> !url.contains("forbidden"));

    @BeforeEach
    void setup() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
        server.start();
        base = "http://127.0.0.1:" + server.getAddress().getPort();
    }

    @AfterEach
    void tearDown() throws IOException {
        server.stop(0);
        client.close();
    }

    @Test
    void shouldReadTitleAndFavicon() {
        page("/page", "text/html; charset=UTF-8", "<head><title> Olá &amp; mundo </title><link rel='shortcut icon' href='/img/i.png'></head>");

        assertThat(client.fetch(base + "/page")).contains(new UrlMetadataDTO("Olá & mundo", base + "/img/i.png"));
    }

    @Test
    void shouldUseTheCharsetOfThePage() {
        server.createContext("/latin", exchange -> respond(
                exchange, 200, "text/html; charset=ISO-8859-1", "<title>Ação</title>", StandardCharsets.ISO_8859_1
        ));

        assertThat(client.fetch(base + "/latin").orElseThrow().title()).isEqualTo("Ação");
    }

    @Test
    void shouldUseOgTitleAndDefaultFavicon() {
        page("/og", "text/html", "<meta property='og:title' content='From og'>");

        assertThat(client.fetch(base + "/og")).contains(new UrlMetadataDTO("From og", base + "/favicon.ico"));
    }

    @Test
    void shouldLimitTheTitle() {
        page("/long", "text/html", "<title>" + "a".repeat(1000) + "</title>");

        assertThat(client.fetch(base + "/long").orElseThrow().title()).hasSize(255);
    }

    @Test
    void shouldValidateEachRedirect() {
        AtomicInteger hits = new AtomicInteger();
        redirect("/ok", "/target");
        page("/target", "text/html", "<title>Target</title>");
        redirect("/bad", "/forbidden");
        server.createContext("/forbidden", exchange -> {
            hits.incrementAndGet();
            respond(exchange, 200, "text/html", "<title>Secret</title>", StandardCharsets.UTF_8);
        });
        redirect("/loop", "/loop");

        assertThat(client.fetch(base + "/ok").orElseThrow().title()).isEqualTo("Target");
        assertThat(client.fetch(base + "/bad")).isEmpty();
        assertThat(hits).hasValue(0);
        assertThat(client.fetch(base + "/loop")).isEmpty();
    }

    @Test
    void shouldIgnoreWhatIsNotAnHtmlPage() {
        page("/json", "application/json", "{}");
        server.createContext("/error", exchange -> respond(exchange, 500, "text/html", "<title>Error</title>", StandardCharsets.UTF_8));

        assertThat(client.fetch(base + "/json")).isEmpty();
        assertThat(client.fetch(base + "/error")).isEmpty();
    }

    @Test
    void shouldStopAPageThatNeverEnds() {
        server.createContext("/slow", exchange -> {
            exchange.getResponseHeaders().add("Content-Type", "text/html");
            exchange.sendResponseHeaders(200, 0);

            try (var body = exchange.getResponseBody()) {
                while (true) {
                    body.write(' ');
                    body.flush();
                    Thread.sleep(200);
                }
            } catch (InterruptedException | IOException ignored) {
                // The client closed the connection
            }
        });

        assertTimeout(Duration.ofSeconds(12), () -> assertThat(client.fetch(base + "/slow")).isEmpty());
    }

    @Test
    void shouldNeverConnectToTheInternalNetwork() throws IOException {
        AtomicInteger hits = new AtomicInteger();
        server.createContext("/", exchange -> {
            hits.incrementAndGet();
            respond(exchange, 200, "text/html", "<title>Secret</title>", StandardCharsets.UTF_8);
        });

        HttpUrlMetadataClient real = new HttpUrlMetadataClient();
        // The url is accepted, but the name points to the internal network
        HttpUrlMetadataClient onlyDns = new HttpUrlMetadataClient(new PublicDnsResolver(), url -> true);

        assertThat(real.fetch(base)).isEmpty();
        assertThat(onlyDns.fetch("http://localhost:" + server.getAddress().getPort())).isEmpty();
        assertThat(hits).hasValue(0);
        assertThatThrownBy(() -> new PublicDnsResolver().resolve("localhost")).isInstanceOf(UnknownHostException.class);

        real.close();
        onlyDns.close();
    }

    private void page(String path, String type, String html) {
        server.createContext(path, exchange -> respond(exchange, 200, type, html, StandardCharsets.UTF_8));
    }

    private void redirect(String path, String location) {
        server.createContext(path, exchange -> {
            exchange.getResponseHeaders().add("Location", location);
            exchange.sendResponseHeaders(302, -1);
            exchange.close();
        });
    }

    private void respond(HttpExchange exchange, int status, String type, String body, Charset charset) throws IOException {
        byte[] bytes = body.getBytes(charset);
        exchange.getResponseHeaders().add("Content-Type", type);
        exchange.sendResponseHeaders(status, bytes.length);
        exchange.getResponseBody().write(bytes);
        exchange.close();
    }
}

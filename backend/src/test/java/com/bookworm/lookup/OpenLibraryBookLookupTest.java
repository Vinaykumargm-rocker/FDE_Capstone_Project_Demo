package com.bookworm.lookup;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;

/** Exercises the real HTTP client against a local fake of Open Library (the real site is never called). */
class OpenLibraryBookLookupTest {

    private HttpServer server;

    @BeforeEach
    void start() throws Exception {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        // Like the real site, a known ISBN redirects to the edition document.
        server.createContext("/isbn/9780140328721.json", ex -> {
            ex.getResponseHeaders().add("Location", "/books/OL1M.json");
            ex.sendResponseHeaders(302, -1);
            ex.close();
        });
        server.createContext("/books/OL1M.json", ex -> respond(ex, 200, "{\"title\":\"Fantastic Mr Fox\"}"));
        server.createContext("/isbn/9780000000002.json", ex -> respond(ex, 404, "{}"));
        server.createContext("/isbn/9781111111113.json", ex -> respond(ex, 500, "{}"));
        server.start();
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    private static void respond(com.sun.net.httpserver.HttpExchange ex, int code, String body) throws java.io.IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().add("Content-Type", "application/json");
        ex.sendResponseHeaders(code, bytes.length);
        ex.getResponseBody().write(bytes);
        ex.close();
    }

    private OpenLibraryBookLookup lookup(boolean enabled, String baseUrl) {
        return new OpenLibraryBookLookup(enabled, baseUrl, 1000, new ObjectMapper());
    }

    private String baseUrl() {
        return "http://127.0.0.1:" + server.getAddress().getPort();
    }

    @Test
    void knownIsbnFollowsTheRedirectAndReturnsTheTitle() {
        BookLookup.Result result = lookup(true, baseUrl()).lookup("9780140328721");
        assertThat(result.outcome()).isEqualTo(BookLookup.Outcome.FOUND);
        assertThat(result.title()).isEqualTo("Fantastic Mr Fox");
    }

    @Test
    void unknownIsbnIsNotFound() {
        assertThat(lookup(true, baseUrl()).lookup("9780000000002").outcome()).isEqualTo(BookLookup.Outcome.NOT_FOUND);
    }

    @Test
    void serverErrorUnreachableHostAndDisabledAreUnavailable() {
        assertThat(lookup(true, baseUrl()).lookup("9781111111113").outcome()).isEqualTo(BookLookup.Outcome.UNAVAILABLE);
        assertThat(lookup(true, "http://127.0.0.1:1").lookup("9780140328721").outcome())
                .isEqualTo(BookLookup.Outcome.UNAVAILABLE);
        assertThat(lookup(false, baseUrl()).lookup("9780140328721").outcome()).isEqualTo(BookLookup.Outcome.UNAVAILABLE);
    }
}

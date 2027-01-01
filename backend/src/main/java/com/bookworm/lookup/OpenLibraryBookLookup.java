package com.bookworm.lookup;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

import java.net.http.HttpClient;
import java.time.Duration;

/**
 * Looks an ISBN up on Open Library (free, no API key). Short timeouts; any failure is UNAVAILABLE so a customer's
 * request is never blocked by the internet. Switch off with {@code app.book-lookup.enabled=false}.
 */
@Slf4j
@Component
public class OpenLibraryBookLookup implements BookLookup {

    private final boolean enabled;
    private final ObjectMapper mapper;
    private final RestClient client;

    public OpenLibraryBookLookup(@Value("${app.book-lookup.enabled:true}") boolean enabled,
                                 @Value("${app.book-lookup.base-url:https://openlibrary.org}") String baseUrl,
                                 @Value("${app.book-lookup.timeout-ms:3000}") long timeoutMs,
                                 ObjectMapper mapper) {
        this.enabled = enabled;
        this.mapper = mapper;
        HttpClient http = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NORMAL)
                .connectTimeout(Duration.ofMillis(timeoutMs)).build();
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(http);
        factory.setReadTimeout(Duration.ofMillis(timeoutMs));
        this.client = RestClient.builder().baseUrl(baseUrl).requestFactory(factory).build();
    }

    @Override
    public Result lookup(String isbn) {
        if (!enabled) {
            return new Result(Outcome.UNAVAILABLE, null);
        }
        try {
            String body = client.get().uri("/isbn/{isbn}.json", isbn).retrieve().body(String.class);
            JsonNode title = mapper.readTree(body).path("title");
            return new Result(Outcome.FOUND, title.isTextual() ? title.asText() : null);
        } catch (HttpClientErrorException.NotFound ex) {
            return new Result(Outcome.NOT_FOUND, null);
        } catch (Exception ex) {
            log.warn("Open Library lookup for {} failed: {}", isbn, ex.toString());
            return new Result(Outcome.UNAVAILABLE, null);
        }
    }
}

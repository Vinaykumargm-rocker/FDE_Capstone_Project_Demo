package com.bookworm.controller;

import com.bookworm.entity.User;
import com.bookworm.lookup.BookLookup;
import com.bookworm.validation.Isbn;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Book requests: customers ask for books the store does not carry, admins review them. Open Library is mocked. */
class BookRequestIntegrationTest extends ApiTestSupport {

    private static final String VALID_ISBN13 = "978-0-14-032872-1";
    private static final String VALID_ISBN13_PLAIN = "9780140328721";

    private int create(String token, Map<String, Object> body) throws Exception {
        when(bookLookup.lookup(VALID_ISBN13_PLAIN)).thenReturn(new BookLookup.Result(BookLookup.Outcome.NOT_FOUND, null));
        String json = send(post("/api/book-requests"), token, body).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(json, "$.id");
    }

    @Test
    void isbnChecksums() {
        assertThat(Isbn.isValid(Isbn.normalize(VALID_ISBN13))).isTrue();
        assertThat(Isbn.isValid("0140328726")).isTrue();
        assertThat(Isbn.isValid(Isbn.normalize("0-8044-2957-x"))).isTrue();
        assertThat(Isbn.isValid("9780140328722")).isFalse();
        assertThat(Isbn.isValid("0140328727")).isFalse();
        assertThat(Isbn.isValid("12345")).isFalse();
        assertThat(Isbn.isValid("97801403287AB")).isFalse();
    }

    @Test
    void knownIsbnIsVerifiedAndNormalised() throws Exception {
        when(bookLookup.lookup(VALID_ISBN13_PLAIN))
                .thenReturn(new BookLookup.Result(BookLookup.Outcome.FOUND, "Fantastic Mr Fox"));

        send(post("/api/book-requests"), register(),
                Map.of("title", " Fantastic Mr Fox ", "author", "Roald Dahl", "isbn", VALID_ISBN13))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("SUBMITTED"))
                .andExpect(jsonPath("$.title").value("Fantastic Mr Fox"))
                .andExpect(jsonPath("$.isbn").value(VALID_ISBN13_PLAIN))
                .andExpect(jsonPath("$.verified").value(true))
                .andExpect(jsonPath("$.verificationNote").value("Found in Open Library: Fantastic Mr Fox"));
    }

    @Test
    void unknownIsbnIsSavedButUnverified() throws Exception {
        when(bookLookup.lookup(VALID_ISBN13_PLAIN)).thenReturn(new BookLookup.Result(BookLookup.Outcome.NOT_FOUND, null));

        send(post("/api/book-requests"), register(),
                Map.of("title", "Some Book", "author", "Some Author", "isbn", VALID_ISBN13_PLAIN))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.verified").value(false))
                .andExpect(jsonPath("$.verificationNote").value("ISBN is well-formed but was not found in Open Library"));
    }

    @Test
    void lookupFailureNeverBlocksTheRequest() throws Exception {
        when(bookLookup.lookup(VALID_ISBN13_PLAIN))
                .thenReturn(new BookLookup.Result(BookLookup.Outcome.UNAVAILABLE, null));

        send(post("/api/book-requests"), register(),
                Map.of("title", "Some Book", "author", "Some Author", "isbn", VALID_ISBN13_PLAIN))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("SUBMITTED"))
                .andExpect(jsonPath("$.verified").value(false))
                .andExpect(jsonPath("$.verificationNote").value("Open Library could not be reached, so the book is not verified"));
    }

    @Test
    void requestWithoutIsbnIsRejected() throws Exception {
        String token = register();
        send(post("/api/book-requests"), token, Map.of("title", "No Isbn Book", "author", "Anon"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors.isbn").exists());
        send(post("/api/book-requests"), token, Map.of("title", "No Isbn Book", "author", "Anon", "isbn", "  "))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors.isbn").exists());
        verify(bookLookup, never()).lookup(anyString());
    }

    @Test
    void badChecksumAndMissingFieldsAreRejected() throws Exception {
        String token = register();
        send(post("/api/book-requests"), token,
                Map.of("title", "Some Book", "author", "Some Author", "isbn", "9780140328722"))
                .andExpect(status().isBadRequest());
        verify(bookLookup, never()).lookup(anyString());
        send(post("/api/book-requests"), token, Map.of("author", "Some Author"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors.title").exists());
        send(get("/api/book-requests"), token, null).andExpect(status().isOk()).andExpect(jsonPath("$").isEmpty());
    }

    @Test
    void customersSeeOnlyTheirOwnRequests() throws Exception {
        String alice = register();
        String bob = register();
        int aliceRequest = create(alice, Map.of("title", "Alice Book", "author", "A", "isbn", VALID_ISBN13_PLAIN));
        create(bob, Map.of("title", "Bob Book", "author", "B", "isbn", VALID_ISBN13_PLAIN));

        send(get("/api/book-requests"), alice, null).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].title").value("Alice Book"));
        send(get("/api/book-requests/" + aliceRequest), alice, null).andExpect(status().isOk());
        send(get("/api/book-requests/" + aliceRequest), bob, null).andExpect(status().isNotFound());
        mvc.perform(get("/api/book-requests")).andExpect(status().isUnauthorized());
    }

    @Test
    void adminReviewsRequestsAndTheCustomerSeesTheOutcome() throws Exception {
        String customer = register();
        String admin = adminToken();
        int id = create(customer, Map.of("title", "Wanted Book", "author", "Wanted Author", "isbn", VALID_ISBN13_PLAIN));

        // customers cannot use the admin endpoints
        send(get("/api/admin/book-requests"), customer, null).andExpect(status().isForbidden());
        send(put("/api/admin/book-requests/" + id), customer, Map.of("status", "APPROVED"))
                .andExpect(status().isForbidden());

        send(get("/api/admin/book-requests?status=SUBMITTED"), admin, null).andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id==" + id + ")].requesterEmail").isNotEmpty());

        send(put("/api/admin/book-requests/" + id), admin, Map.of("status", "APPROVED", "adminNote", " Ordering it "))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"))
                .andExpect(jsonPath("$.adminNote").value("Ordering it"));

        send(get("/api/book-requests/" + id), customer, null)
                .andExpect(jsonPath("$.status").value("APPROVED"))
                .andExpect(jsonPath("$.adminNote").value("Ordering it"));
        send(get("/api/admin/book-requests?status=SUBMITTED"), admin, null)
                .andExpect(jsonPath("$[*].id", not(hasItem(id))));
        send(get("/api/admin/book-requests?status=APPROVED"), admin, null)
                .andExpect(jsonPath("$[*].id", hasItem(id)));

        send(put("/api/admin/book-requests/" + id), admin, Map.of("status", "SHIPPED"))
                .andExpect(status().isBadRequest());
        send(put("/api/admin/book-requests/999999"), admin, Map.of("status", "ADDED"))
                .andExpect(status().isNotFound());
    }

    private String adminToken() throws Exception {
        String email = "admin" + SEQ.incrementAndGet() + "@example.com";
        String json = register(Map.of("name", "Admin", "email", email, "password", "password123"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        User user = users.findByEmail(email).orElseThrow();
        user.setRole(User.Role.ADMIN);
        users.save(user);
        return JsonPath.read(json, "$.token");
    }
}

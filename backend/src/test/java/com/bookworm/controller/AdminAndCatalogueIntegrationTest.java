package com.bookworm.controller;

import com.bookworm.config.AdminBootstrap;
import com.bookworm.entity.Author;
import com.bookworm.entity.Book;
import com.bookworm.entity.Category;
import com.bookworm.entity.User;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Admin role, members-only (entitlement) browsing, cross-sell, up-sell and the store policies. */
class AdminAndCatalogueIntegrationTest extends ApiTestSupport {

    @Autowired PasswordEncoder passwordEncoder;

    // ---- roles -----------------------------------------------------------------------------------------------

    @Test
    void adminEndpointsNeedLoginAndTheAdminRole() throws Exception {
        Map<String, Object> body = Map.of("name", "Cat-" + SEQ.incrementAndGet());
        mvc.perform(post("/api/admin/categories").contentType("application/json")
                .content(mapper.writeValueAsString(body))).andExpect(status().isUnauthorized());
        send(post("/api/admin/categories"), register(), body).andExpect(status().isForbidden());
        send(post("/api/admin/categories"), adminToken(), body).andExpect(status().isCreated());
    }

    @Test
    void newUsersAreCustomers() throws Exception {
        String json = register(Map.of("name", "Plain", "email", "plain" + SEQ.incrementAndGet() + "@example.com",
                "password", "password123")).andExpect(status().isCreated())
                .andExpect(jsonPath("$.user.role").value("CUSTOMER")).andReturn().getResponse().getContentAsString();
        assertThat(JsonPath.<String>read(json, "$.token")).isNotBlank();
    }

    @Test
    void adminBootstrapCreatesAndPromotesOnlyWhenConfigured() throws Exception {
        String email = "boss" + SEQ.incrementAndGet() + "@example.com";

        AdminBootstrap unconfigured = new AdminBootstrap(users, passwordEncoder);
        ReflectionTestUtils.setField(unconfigured, "email", "");
        ReflectionTestUtils.setField(unconfigured, "password", "");
        unconfigured.run();
        assertThat(users.findByEmail(email)).isEmpty();

        AdminBootstrap configured = new AdminBootstrap(users, passwordEncoder);
        ReflectionTestUtils.setField(configured, "email", email.toUpperCase());
        ReflectionTestUtils.setField(configured, "password", "Str0ngPassw0rd");
        configured.run();
        mvc.perform(post("/api/auth/login").contentType("application/json")
                        .content(mapper.writeValueAsString(Map.of("email", email, "password", "Str0ngPassw0rd"))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.user.role").value("ADMIN"));

        // An existing customer is promoted and keeps the password they already had.
        String customer = "cust" + SEQ.incrementAndGet() + "@example.com";
        register(Map.of("name", "Cust", "email", customer, "password", "password123")).andExpect(status().isCreated());
        AdminBootstrap promote = new AdminBootstrap(users, passwordEncoder);
        ReflectionTestUtils.setField(promote, "email", customer);
        ReflectionTestUtils.setField(promote, "password", "SomethingElse1");
        promote.run();
        assertThat(users.findByEmail(customer).orElseThrow().getRole()).isEqualTo(User.Role.ADMIN);
        mvc.perform(post("/api/auth/login").contentType("application/json")
                        .content(mapper.writeValueAsString(Map.of("email", customer, "password", "password123"))))
                .andExpect(status().isOk());
    }

    // ---- admin catalogue API ---------------------------------------------------------------------------------

    @Test
    void adminManagesCategoriesAuthorsAndBooks() throws Exception {
        String admin = adminToken();
        String name = "Gardening-" + SEQ.incrementAndGet();

        String created = send(post("/api/admin/categories"), admin, Map.of("name", name, "membersOnly", false))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.membersOnly").value(false))
                .andReturn().getResponse().getContentAsString();
        long categoryId = ((Number) JsonPath.read(created, "$.id")).longValue();
        send(post("/api/admin/categories"), admin, Map.of("name", name.toLowerCase()))
                .andExpect(status().isConflict());
        send(put("/api/admin/categories/" + categoryId), admin, Map.of("name", name + " Club", "membersOnly", true))
                .andExpect(status().isOk()).andExpect(jsonPath("$.membersOnly").value(true));
        send(put("/api/admin/categories/999999"), admin, Map.of("name", "Nope")).andExpect(status().isNotFound());
        send(post("/api/admin/categories"), admin, Map.of("name", " ")).andExpect(status().isBadRequest());

        String author = send(post("/api/admin/authors"), admin, Map.of("name", "New Author", "bio", "Writes."))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        long authorId = ((Number) JsonPath.read(author, "$.id")).longValue();

        Map<String, Object> request = Map.of("title", "Planting Basics", "format", "PAPERBACK", "language", "English",
                "price", 250, "stock", 7, "deliveryDays", 4, "authorId", authorId, "categoryIds", List.of(categoryId));
        String book = send(post("/api/admin/books"), admin, request).andExpect(status().isCreated())
                .andExpect(jsonPath("$.book.title").value("Planting Basics"))
                .andExpect(jsonPath("$.inStock").value(true)).andReturn().getResponse().getContentAsString();
        long bookId = ((Number) JsonPath.read(book, "$.book.id")).longValue();
        assertThat(books.findById(bookId).orElseThrow().getStock()).isEqualTo(7);

        Map<String, Object> edit = new java.util.HashMap<>(request);
        edit.put("price", 275.50);
        edit.put("stock", 0);
        send(put("/api/admin/books/" + bookId), admin, edit).andExpect(status().isOk())
                .andExpect(jsonPath("$.book.price").value(275.50)).andExpect(jsonPath("$.inStock").value(false));

        edit.put("price", 0);
        send(put("/api/admin/books/" + bookId), admin, edit).andExpect(status().isBadRequest());
        edit.put("price", 100);
        edit.put("authorId", 999999);
        send(put("/api/admin/books/" + bookId), admin, edit).andExpect(status().isNotFound());
        edit.put("authorId", authorId);
        edit.put("categoryIds", List.of(categoryId, 999999));
        send(put("/api/admin/books/" + bookId), admin, edit).andExpect(status().isNotFound());
        send(put("/api/admin/books/999999"), admin, request).andExpect(status().isNotFound());
    }

    @Test
    void adminListsEveryBookWithEditableFieldsAndEditsAnAuthor() throws Exception {
        String admin = adminToken();
        Category cat = category();
        Book book = bookIn(0, cat);
        book.setStock(13);
        book.setDeliveryDays(9);
        books.save(book);

        send(get("/api/admin/books"), register(), null).andExpect(status().isForbidden());
        String listed = send(get("/api/admin/books"), admin, null).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        List<Map<String, Object>> mine = JsonPath.read(listed, "$[?(@.id==" + book.getId() + ")]");
        assertThat(mine).hasSize(1);
        assertThat(mine.get(0)).containsEntry("stock", 13).containsEntry("deliveryDays", 9)
                .containsEntry("authorName", book.getAuthor().getName());
        assertThat(mine.get(0).get("categoryIds")).isEqualTo(List.of(cat.getId().intValue()));

        Long authorId = book.getAuthor().getId();
        send(put("/api/admin/authors/" + authorId), register(), Map.of("name", "X")).andExpect(status().isForbidden());
        send(put("/api/admin/authors/" + authorId), admin, Map.of("name", " Renamed ", "bio", "New bio"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.name").value("Renamed"))
                .andExpect(jsonPath("$.bio").value("New bio"));
        send(put("/api/admin/authors/" + authorId), admin, Map.of("name", " ")).andExpect(status().isBadRequest());
        send(put("/api/admin/authors/999999"), admin, Map.of("name", "Nobody")).andExpect(status().isNotFound());
        assertThat(authors.findById(authorId).orElseThrow().getName()).isEqualTo("Renamed");
    }

    // ---- entitlement -----------------------------------------------------------------------------------------

    @Test
    void membersOnlyCategoriesAndBooksAreHiddenFromGuests() throws Exception {
        Category secret = categories.save(Category.builder().name("Secret-" + SEQ.incrementAndGet())
                .membersOnly(true).build());
        Category open = category();
        Book hidden = bookIn(100000, secret);
        Book shared = bookIn(99999, secret, open);
        Book visible = bookIn(99998, open);
        String member = register();

        // Categories
        mvc.perform(get("/api/categories")).andExpect(jsonPath("$[*].name", not(hasItem(secret.getName()))));
        mvc.perform(get("/api/categories").header("Authorization", "Bearer " + member))
                .andExpect(jsonPath("$[*].name", hasItem(secret.getName())));

        // Detail
        mvc.perform(get("/api/books/" + hidden.getId())).andExpect(status().isNotFound());
        mvc.perform(get("/api/books/" + hidden.getId() + "/reviews")).andExpect(status().isNotFound());
        mvc.perform(get("/api/books/" + hidden.getId() + "/related")).andExpect(status().isNotFound());
        mvc.perform(get("/api/books/" + hidden.getId()).header("Authorization", "Bearer " + member))
                .andExpect(status().isOk());
        mvc.perform(get("/api/books/" + shared.getId())).andExpect(status().isOk());

        // Lists
        mvc.perform(get("/api/books").param("q", hidden.getTitle())).andExpect(jsonPath("$.totalElements").value(0));
        mvc.perform(get("/api/books").param("q", hidden.getTitle()).header("Authorization", "Bearer " + member))
                .andExpect(jsonPath("$.totalElements").value(1));
        mvc.perform(get("/api/books").param("category", secret.getName()))
                .andExpect(jsonPath("$.totalElements").value(0));
        mvc.perform(get("/api/books").param("category", secret.getName()).header("Authorization", "Bearer " + member))
                .andExpect(jsonPath("$.totalElements").value(2));
        mvc.perform(get("/api/books").param("q", shared.getTitle())).andExpect(jsonPath("$.totalElements").value(1));
        mvc.perform(get("/api/books/bestsellers"))
                .andExpect(jsonPath("$[*].id", not(hasItem(hidden.getId().intValue()))))
                .andExpect(jsonPath("$[*].id", hasItem(visible.getId().intValue())));
        mvc.perform(get("/api/books/bestsellers").header("Authorization", "Bearer " + member))
                .andExpect(jsonPath("$[*].id", hasItem(hidden.getId().intValue())));
    }

    // ---- cross-sell ------------------------------------------------------------------------------------------

    @Test
    void crossSellRanksCoPurchasesThenSameAuthor() throws Exception {
        Category cat = category();
        Author author = authors.save(Author.builder().name("Author " + SEQ.incrementAndGet()).build());
        Book a = bookBy(author, "100", 4.0, cat);
        Book b = bookBy(null, "100", 4.0, cat);
        Book c = bookBy(null, "100", 4.0, cat);
        Book sameAuthor = bookBy(author, "100", 4.0, cat);
        Book unrelated = bookBy(null, "100", 4.0, cat);

        buyAll(register(), a, b, c);
        buyAll(register(), a, b);
        buyAll(register(), unrelated);

        List<Integer> ids = ids(mvc.perform(get("/api/books/" + a.getId() + "/cross-sell"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        assertThat(ids).containsExactly(b.getId().intValue(), c.getId().intValue(), sameAuthor.getId().intValue());

        // A book nobody has bought is still topped up from its author's other books.
        assertThat(ids(mvc.perform(get("/api/books/" + sameAuthor.getId() + "/cross-sell"))
                .andReturn().getResponse().getContentAsString())).containsExactly(a.getId().intValue());
        mvc.perform(get("/api/books/999999/cross-sell")).andExpect(status().isNotFound());
    }

    @Test
    void crossSellDoesNotRevealMembersOnlyBooksToGuests() throws Exception {
        Category secret = categories.save(Category.builder().name("Secret-" + SEQ.incrementAndGet())
                .membersOnly(true).build());
        Category open = category();
        Book a = bookBy(null, "100", 4.0, open);
        Book hidden = bookBy(null, "100", 4.0, secret);
        buyAll(register(), a, hidden);

        mvc.perform(get("/api/books/" + a.getId() + "/cross-sell")).andExpect(jsonPath("$.length()").value(0));
        mvc.perform(get("/api/books/" + a.getId() + "/cross-sell").header("Authorization", "Bearer " + register()))
                .andExpect(jsonPath("$[0].id").value(hidden.getId().intValue()));
    }

    // ---- up-sell ---------------------------------------------------------------------------------------------

    @Test
    void upSellOffersPricierBooksOfTheSameCategoryRatedAtLeastAsWell() throws Exception {
        Category cat = category();
        Book base = bookBy(null, "100", 4.0, cat);
        bookBy(null, "50", 5.0, cat);                       // cheaper: no
        bookBy(null, "200", 3.0, cat);                      // pricier but rated worse: no
        bookBy(null, "100", 5.0, cat);                      // same price: no
        bookBy(null, "300", 4.0, category());               // other category: no
        Book third = bookBy(null, "120", 4.0, cat);
        Book first = bookBy(null, "300", 4.5, cat);
        Book second = bookBy(null, "150", 4.5, cat);

        assertThat(ids(mvc.perform(get("/api/books/" + base.getId() + "/up-sell"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString()))
                .containsExactly(second.getId().intValue(), first.getId().intValue(), third.getId().intValue())
                .doesNotContain(base.getId().intValue());
        mvc.perform(get("/api/books/999999/up-sell")).andExpect(status().isNotFound());
    }

    // ---- store -----------------------------------------------------------------------------------------------

    @Test
    void storePoliciesArePublicAndMatchTheRulesTheServicesEnforce() throws Exception {
        mvc.perform(get("/api/store")).andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Book Worm"))
                .andExpect(jsonPath("$.policies.taxRatePercent").value(12))
                .andExpect(jsonPath("$.policies.deliveryCharge").value(40))
                .andExpect(jsonPath("$.policies.freeDeliveryThreshold").value(500))
                .andExpect(jsonPath("$.policies.cancellationWindowHours").value(48))
                .andExpect(jsonPath("$.policies.returnWindowDays").value(7))
                .andExpect(jsonPath("$.policies.ebooksReturnable").value(false));
    }

    // ---- helpers ---------------------------------------------------------------------------------------------

    private String adminToken() throws Exception {
        String email = "admin" + SEQ.incrementAndGet() + "@example.com";
        String json = register(Map.of("name", "Admin", "email", email, "password", "password123"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        User user = users.findByEmail(email).orElseThrow();
        user.setRole(User.Role.ADMIN);
        users.save(user);
        return JsonPath.read(json, "$.token");
    }

    private Book bookIn(int copiesSold, Category... cats) {
        Author author = authors.save(Author.builder().name("Author " + SEQ.incrementAndGet()).build());
        return books.save(Book.builder().title("Title " + SEQ.incrementAndGet()).format(Book.Format.PAPERBACK)
                .language("English").price(new BigDecimal("100")).stock(50).copiesSold(copiesSold).author(author)
                .categories(new HashSet<>(Set.of(cats))).build());
    }

    private Book bookBy(Author author, String price, double rating, Category cat) {
        Author owner = author != null ? author
                : authors.save(Author.builder().name("Author " + SEQ.incrementAndGet()).build());
        return books.save(Book.builder().title("Title " + SEQ.incrementAndGet()).format(Book.Format.PAPERBACK)
                .language("English").price(new BigDecimal(price)).rating(rating).stock(50).author(owner)
                .categories(new HashSet<>(Set.of(cat))).build());
    }

    /** One confirmed order containing one copy of each book. */
    private void buyAll(String token, Book... bought) throws Exception {
        long addressId = createAddress(token);
        for (Book book : bought) {
            send(post("/api/cart/items"), token, Map.of("bookId", book.getId(), "quantity", 1))
                    .andExpect(status().isCreated());
        }
        int orderId = createOrder(token, addressId, false);
        send(post("/api/orders/" + orderId + "/payments"), token, cardPayment(VALID_CARD, "12/2099"))
                .andExpect(status().isOk());
    }

    private static List<Integer> ids(String json) {
        return JsonPath.read(json, "$[*].id");
    }
}

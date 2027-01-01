package com.bookworm.controller;

import com.bookworm.entity.Author;
import com.bookworm.entity.Book;
import com.bookworm.entity.Category;
import com.bookworm.lookup.BookLookup;
import com.bookworm.payment.PaymentGateway;
import com.bookworm.repository.AuthorRepository;
import com.bookworm.repository.BookRepository;
import com.bookworm.repository.CategoryRepository;
import com.bookworm.repository.CouponRepository;
import com.bookworm.repository.OrderRepository;
import com.bookworm.repository.PaymentRepository;
import com.bookworm.repository.UserRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jayway.jsonpath.JsonPath;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.boot.test.mock.mockito.SpyBean;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.math.BigDecimal;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicInteger;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Shared Spring context (H2) and helpers for the end-to-end tests. All subclasses use the same context
 * configuration, so the application is started once for the whole test run.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
abstract class ApiTestSupport {

    protected static final AtomicInteger SEQ = new AtomicInteger();
    protected static final String VALID_CARD = "4111 1111 1111 1111";

    @Autowired protected MockMvc mvc;
    @Autowired protected ObjectMapper mapper;
    @Autowired protected BookRepository books;
    @Autowired protected AuthorRepository authors;
    @Autowired protected CategoryRepository categories;
    @Autowired protected CouponRepository coupons;
    @Autowired protected OrderRepository orders;
    @Autowired protected PaymentRepository payments;
    @Autowired protected UserRepository users;
    @SpyBean protected PaymentGateway gateway;
    /** Open Library is never called from tests. */
    @MockBean protected BookLookup bookLookup;

    /** MockMvc runs on the test thread inside the payment transaction; another thread gives an independent commit. */
    protected static void inSeparateTransaction(Runnable work) {
        CompletableFuture.runAsync(work).join();
    }

    protected int createOrder(String token, long addressId, boolean redeemPoints) throws Exception {
        String json = send(post("/api/orders"), token, Map.of("addressId", addressId, "redeemGiftPoints", redeemPoints))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return JsonPath.read(json, "$.id");
    }

    /** Puts one copy in the cart and creates an unpaid order; returns the order id. */
    protected int pendingOrder(String token, Book book, boolean redeemPoints) throws Exception {
        long addressId = createAddress(token);
        send(post("/api/cart/items"), token, Map.of("bookId", book.getId(), "quantity", 1))
                .andExpect(status().isCreated());
        return createOrder(token, addressId, redeemPoints);
    }

    protected ResultActions register(Map<String, String> body) throws Exception {
        return mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(body)));
    }

    protected Category category() {
        return categories.save(Category.builder().name("Cat-" + SEQ.incrementAndGet()).build());
    }

    protected Book book(String price, int stock, Category category) {
        Author author = authors.save(Author.builder().name("Author " + SEQ.incrementAndGet()).build());
        return books.save(Book.builder().title("Book " + SEQ.incrementAndGet()).format(Book.Format.PAPERBACK)
                .language("English").price(new BigDecimal(price)).stock(stock).author(author)
                .categories(new HashSet<>(Set.of(category))).build());
    }

    protected String register() throws Exception {
        String email = "user" + SEQ.incrementAndGet() + "@example.com";
        String json = mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(
                                Map.of("name", "Test User", "email", email, "password", "password123"))))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return JsonPath.read(json, "$.token");
    }

    protected long createAddress(String token) throws Exception {
        Map<String, String> address = Map.of("firstName", "Asha", "lastName", "Rao", "addressLine", "12 MG Road",
                "email", "asha@example.com", "city", "Bengaluru", "pinCode", "560001", "phone", "9876543210",
                "state", "Karnataka");
        String json = send(post("/api/addresses"), token, address).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(json, "$.id")).longValue();
    }

    /** Adds the book to the cart, creates an order and pays it; returns the order id. */
    protected int buy(String token, Book book, int quantity) throws Exception {
        long addressId = createAddress(token);
        send(post("/api/cart/items"), token, Map.of("bookId", book.getId(), "quantity", quantity))
                .andExpect(status().isCreated());
        String order = send(post("/api/orders"), token, Map.of("addressId", addressId))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        int orderId = JsonPath.read(order, "$.id");
        send(post("/api/orders/" + orderId + "/payments"), token, cardPayment(VALID_CARD, "12/2099"))
                .andExpect(status().isOk());
        return orderId;
    }

    protected Map<String, String> cardPayment(String card, String expiry) {
        return Map.of("method", "CREDIT_CARD", "cardNumber", card, "nameOnCard", "Asha Rao", "cvv", "123",
                "expiry", expiry);
    }

    protected ResultActions send(org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder request,
                               String token, Object body) throws Exception {
        request.header("Authorization", "Bearer " + token);
        if (body != null) {
            request.contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(body));
        }
        return mvc.perform(request);
    }
}
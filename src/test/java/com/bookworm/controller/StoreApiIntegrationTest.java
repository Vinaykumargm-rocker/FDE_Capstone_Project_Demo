package com.bookworm.controller;

import com.bookworm.entity.Author;
import com.bookworm.entity.Book;
import com.bookworm.entity.Category;
import com.bookworm.entity.Coupon;
import com.bookworm.entity.PurchaseOrder;
import com.bookworm.repository.AuthorRepository;
import com.bookworm.repository.BookRepository;
import com.bookworm.repository.CategoryRepository;
import com.bookworm.repository.CouponRepository;
import com.bookworm.repository.OrderRepository;
import com.bookworm.entity.User;
import com.bookworm.payment.PaymentGateway;
import com.bookworm.repository.PaymentRepository;
import com.bookworm.repository.UserRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.SpyBean;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** End-to-end tests of the customer journey against an in-memory H2 database. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class StoreApiIntegrationTest {

    private static final AtomicInteger SEQ = new AtomicInteger();
    private static final String VALID_CARD = "4111 1111 1111 1111";

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;
    @Autowired BookRepository books;
    @Autowired AuthorRepository authors;
    @Autowired CategoryRepository categories;
    @Autowired CouponRepository coupons;
    @Autowired OrderRepository orders;
    @Autowired PaymentRepository payments;
    @Autowired UserRepository users;
    @SpyBean PaymentGateway gateway;

    @BeforeEach
    void ensureCoupon() {
        coupons.findByCodeIgnoreCase("SAVE100").orElseGet(() -> coupons.save(Coupon.builder()
                .code("SAVE100").discountAmount(new BigDecimal("100")).minOrderValue(new BigDecimal("400"))
                .expiresOn(LocalDate.now().plusYears(1)).build()));
    }

    // ---------- tests ----------

    @Test
    void purchaseFlow_payConfirmsOrder_thenCancelRefundsAndRestoresStock() throws Exception {
        Category cat = category();
        Book book = book("300", 5, cat);
        String token = register();
        long addressId = createAddress(token);

        send(post("/api/cart/items"), token, Map.of("bookId", book.getId(), "quantity", 2))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.itemCount").value(2))
                .andExpect(jsonPath("$.pricing.subtotal").value(600.0))
                .andExpect(jsonPath("$.pricing.tax").value(72.0))
                .andExpect(jsonPath("$.pricing.deliveryCharge").value(0.0))
                .andExpect(jsonPath("$.pricing.total").value(672.0));

        String orderJson = send(post("/api/orders"), token,
                Map.of("addressId", addressId, "couponCode", "save100", "redeemGiftPoints", false))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING_PAYMENT"))
                .andExpect(jsonPath("$.pricing.couponDiscount").value(100.0))
                .andExpect(jsonPath("$.pricing.total").value(572.0))
                .andReturn().getResponse().getContentAsString();
        int orderId = JsonPath.read(orderJson, "$.id");

        send(post("/api/orders/" + orderId + "/payments"), token, cardPayment(VALID_CARD, "12/2099"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Your purchase of the following reads is successful"))
                .andExpect(jsonPath("$.paymentStatus").value("SUCCESS"))
                .andExpect(jsonPath("$.order.status").value("CONFIRMED"))
                .andExpect(jsonPath("$.order.items[0].title").value(book.getTitle()));

        assertThat(books.findById(book.getId()).orElseThrow().getStock()).isEqualTo(3);
        send(get("/api/cart"), token, null).andExpect(jsonPath("$.itemCount").value(0));
        send(get("/api/users/me"), token, null).andExpect(jsonPath("$.giftPoints").value(5));
        send(get("/api/orders"), token, null).andExpect(jsonPath("$.length()").value(1));

        send(post("/api/orders/" + orderId + "/cancel"), token, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));

        assertThat(books.findById(book.getId()).orElseThrow().getStock()).isEqualTo(5);
        send(get("/api/users/me"), token, null).andExpect(jsonPath("$.giftPoints").value(0));
    }

    @Test
    void cancellationIsRejectedAfter48Hours() throws Exception {
        String token = register();
        int orderId = buy(token, book("250", 5, category()), 1);

        PurchaseOrder order = orders.findById((long) orderId).orElseThrow();
        order.setPaidAt(Instant.now().minus(49, ChronoUnit.HOURS));
        orders.save(order);

        send(post("/api/orders/" + orderId + "/cancel"), token, null)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Orders can be cancelled only within 48 hours of purchase"));
    }

    @Test
    void invalidCardIsRejectedAndOrderStaysPending() throws Exception {
        String token = register();
        Book book = book("250", 5, category());
        long addressId = createAddress(token);
        send(post("/api/cart/items"), token, Map.of("bookId", book.getId(), "quantity", 1));
        int orderId = JsonPath.read(send(post("/api/orders"), token, Map.of("addressId", addressId))
                .andReturn().getResponse().getContentAsString(), "$.id");

        send(post("/api/orders/" + orderId + "/payments"), token, cardPayment("1234 5678 9012 3456", "12/2099"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Invalid card number"));
        send(post("/api/orders/" + orderId + "/payments"), token, cardPayment(VALID_CARD, "01/2020"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Card has expired"));

        send(get("/api/orders/" + orderId), token, null).andExpect(jsonPath("$.status").value("PENDING_PAYMENT"));
        assertThat(books.findById(book.getId()).orElseThrow().getStock()).isEqualTo(5);
    }

    @Test
    void catalogueIsPublicAndSupportsCategoryFilterSearchAndSort() throws Exception {
        Category cat = category();
        book("500", 5, cat);
        Book cheap = book("100", 5, cat);
        book("300", 5, category());

        mvc.perform(get("/api/books").param("category", cat.getName()).param("sort", "price_asc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content[0].id").value(cheap.getId()))
                .andExpect(jsonPath("$.content[0].estimatedDelivery").exists());
        mvc.perform(get("/api/books").param("q", cheap.getTitle()))
                .andExpect(jsonPath("$.totalElements").value(1));
        mvc.perform(get("/api/books/" + cheap.getId() + "/related"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
        mvc.perform(get("/api/books/999999")).andExpect(status().isNotFound());
    }

    @Test
    void protectedEndpointsRequireLogin_andValidationErrorsAreReported() throws Exception {
        mvc.perform(get("/api/cart")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/orders")).andExpect(status().isUnauthorized());

        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(Map.of("name", "A", "email", "bad", "password", "123"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.email").exists())
                .andExpect(jsonPath("$.errors.password").exists());

        String email = "dup" + SEQ.incrementAndGet() + "@example.com";
        Map<String, String> body = Map.of("name", "Dup", "email", email, "password", "password123");
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(body))).andExpect(status().isCreated());
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(body))).andExpect(status().isConflict());
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(Map.of("email", email, "password", "wrong-password"))))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void recommendationsFollowOrderHistory_andBuyAgainRefillsCart() throws Exception {
        Category cat = category();
        Book bought = book("250", 5, cat);
        Book other = book("260", 5, cat);
        String token = register();
        int orderId = buy(token, bought, 1);

        send(get("/api/books/recommended"), token, null)
                .andExpect(jsonPath("$[?(@.id==" + other.getId() + ")]").exists())
                .andExpect(jsonPath("$[?(@.id==" + bought.getId() + ")]").doesNotExist());

        send(post("/api/orders/" + orderId + "/buy-again"), token, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].book.id").value(bought.getId()))
                .andExpect(jsonPath("$.itemCount").value(1));
    }

    @Test
    void wishlistAndReviews() throws Exception {
        Book book = book("250", 5, category());
        String token = register();

        send(post("/api/wishlist/" + book.getId()), token, null).andExpect(jsonPath("$.length()").value(1));
        send(post("/api/wishlist/" + book.getId()), token, null).andExpect(jsonPath("$.length()").value(1));
        send(delete("/api/wishlist/" + book.getId()), token, null).andExpect(jsonPath("$.length()").value(0));

        send(post("/api/books/" + book.getId() + "/reviews"), token, Map.of("rating", 5, "text", "Loved it"))
                .andExpect(status().isCreated());
        send(post("/api/books/" + book.getId() + "/reviews"), token, Map.of("rating", 9, "text", "x"))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/books/" + book.getId()))
                .andExpect(jsonPath("$.book.rating").value(5.0));
    }

    @Test
    void chargedCardIsRefunded_whenLastCopyIsTakenDuringPayment() throws Exception {
        String token = register();
        Book book = book("250", 1, category());
        int orderId = pendingOrder(token, book, false);

        // Another customer buys the last copy while this payment is being charged.
        doAnswer(call -> {
            inSeparateTransaction(() -> {
                Book other = books.findById(book.getId()).orElseThrow();
                other.setStock(0);
                books.save(other);
            });
            return call.callRealMethod();
        }).when(gateway).charge(any(), any(), any());

        send(post("/api/orders/" + orderId + "/payments"), token, cardPayment(VALID_CARD, "12/2099"))
                .andExpect(status().isConflict());

        verify(gateway).refund(anyString(), any());
        send(get("/api/orders/" + orderId), token, null).andExpect(jsonPath("$.status").value("PENDING_PAYMENT"));
        assertThat(payments.findByOrder(orders.findById((long) orderId).orElseThrow())).isEmpty();
    }

    @Test
    void chargedCardIsRefunded_whenGiftPointsAreSpentElsewhereDuringPayment() throws Exception {
        String token = register();
        int orderId = pendingOrder(token, book("250", 5, category()), false);
        long userId = ((Number) JsonPath.read(send(get("/api/users/me"), token, null)
                .andReturn().getResponse().getContentAsString(), "$.id")).longValue();

        doAnswer(call -> {
            inSeparateTransaction(() -> {
                User concurrent = users.findById(userId).orElseThrow();
                concurrent.setGiftPoints(concurrent.getGiftPoints() + 1);
                users.save(concurrent);
            });
            return call.callRealMethod();
        }).when(gateway).charge(any(), any(), any());

        send(post("/api/orders/" + orderId + "/payments"), token, cardPayment(VALID_CARD, "12/2099"))
                .andExpect(status().isConflict());

        verify(gateway).refund(anyString(), any());
        send(get("/api/orders/" + orderId), token, null).andExpect(jsonPath("$.status").value("PENDING_PAYMENT"));
    }

    @Test
    void twoUnpaidOrdersCannotSpendTheSameGiftPoints() throws Exception {
        String token = register();
        long userId = ((Number) JsonPath.read(send(get("/api/users/me"), token, null)
                .andReturn().getResponse().getContentAsString(), "$.id")).longValue();
        User user = users.findById(userId).orElseThrow();
        user.setGiftPoints(100);
        users.save(user);

        Book book = book("300", 5, category());
        long addressId = createAddress(token);
        send(post("/api/cart/items"), token, Map.of("bookId", book.getId(), "quantity", 1));
        int first = createOrder(token, addressId, true);
        int second = createOrder(token, addressId, true);

        send(post("/api/orders/" + first + "/payments"), token, cardPayment(VALID_CARD, "12/2099"))
                .andExpect(status().isOk());
        send(post("/api/orders/" + second + "/payments"), token, cardPayment(VALID_CARD, "12/2099"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Gift points balance has changed; please create the order again"));

        verify(gateway, times(1)).charge(any(), any(), any());
        send(get("/api/orders/" + second), token, null).andExpect(jsonPath("$.status").value("PENDING_PAYMENT"));
    }

    @Test
    void declinedCardReturns402_andOrderStaysPending() throws Exception {
        String token = register();
        Book book = book("250", 5, category());
        long addressId = createAddress(token);
        send(post("/api/cart/items"), token, Map.of("bookId", book.getId(), "quantity", 1));
        int orderId = JsonPath.read(send(post("/api/orders"), token, Map.of("addressId", addressId))
                .andReturn().getResponse().getContentAsString(), "$.id");

        send(post("/api/orders/" + orderId + "/payments"), token, cardPayment("4000 0000 0000 0002", "12/2099"))
                .andExpect(status().isPaymentRequired());
        send(post("/api/orders/" + orderId + "/payments"), token, cardPayment("4000 0000 0000 9995", "12/2099"))
                .andExpect(status().isPaymentRequired());

        send(get("/api/orders/" + orderId), token, null).andExpect(jsonPath("$.status").value("PENDING_PAYMENT"));
        assertThat(books.findById(book.getId()).orElseThrow().getStock()).isEqualTo(5);
    }

    @Test
    void cancelStoresGatewayRefundReference() throws Exception {
        String token = register();
        int orderId = buy(token, book("250", 5, category()), 1);

        send(post("/api/orders/" + orderId + "/cancel"), token, null).andExpect(status().isOk());

        PurchaseOrder order = orders.findById((long) orderId).orElseThrow();
        assertThat(payments.findByOrder(order).orElseThrow().getRefundReference()).startsWith("mock_rfd_");
    }

    @Test
    void inputValidationRejectsBadRegistrationAndSearch() throws Exception {
        String email = "val" + SEQ.incrementAndGet() + "@example.com";
        register(Map.of("name", "x".repeat(101), "email", email, "password", "password123"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors.name").exists());
        register(Map.of("name", "Ok", "email", email, "password", "a1".repeat(40)))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors.password").exists());
        register(Map.of("name", "Ok", "email", email, "password", "onlyletters"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors.password").exists());

        mvc.perform(get("/api/books").param("minPrice", "500").param("maxPrice", "100"))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/books").param("sort", "drop_table")).andExpect(status().isBadRequest());
        // '%' must be matched literally, not as a wildcard
        mvc.perform(get("/api/books").param("q", "%")).andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    void brandsListAndFilterBooksByPublisher_andAuthorsAreListed() throws Exception {
        String brand = "Brand " + SEQ.incrementAndGet();
        Book branded = book("120", 5, category());
        branded.setPublisher(brand);
        books.save(branded);
        book("130", 5, category());

        mvc.perform(get("/api/brands")).andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@=='" + brand + "')]").exists());
        mvc.perform(get("/api/books").param("brand", brand.toLowerCase()))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].id").value(branded.getId()));
        mvc.perform(get("/api/books").param("brand", "x".repeat(101))).andExpect(status().isBadRequest());
        mvc.perform(get("/api/authors")).andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id==" + branded.getAuthor().getId() + ")]").exists());
    }

    @Test
    void duplicateReviewIsRejected() throws Exception {
        Book book = book("250", 5, category());
        String token = register();
        send(post("/api/books/" + book.getId() + "/reviews"), token, Map.of("rating", 4, "text", "Good"))
                .andExpect(status().isCreated());
        send(post("/api/books/" + book.getId() + "/reviews"), token, Map.of("rating", 5, "text", "Again"))
                .andExpect(status().isConflict());
    }

    // ---------- helpers ----------

    /** MockMvc runs on the test thread inside the payment transaction; another thread gives an independent commit. */
    private static void inSeparateTransaction(Runnable work) {
        CompletableFuture.runAsync(work).join();
    }

    private int createOrder(String token, long addressId, boolean redeemPoints) throws Exception {
        String json = send(post("/api/orders"), token, Map.of("addressId", addressId, "redeemGiftPoints", redeemPoints))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return JsonPath.read(json, "$.id");
    }

    /** Puts one copy in the cart and creates an unpaid order; returns the order id. */
    private int pendingOrder(String token, Book book, boolean redeemPoints) throws Exception {
        long addressId = createAddress(token);
        send(post("/api/cart/items"), token, Map.of("bookId", book.getId(), "quantity", 1))
                .andExpect(status().isCreated());
        return createOrder(token, addressId, redeemPoints);
    }

    private ResultActions register(Map<String, String> body) throws Exception {
        return mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(body)));
    }

    private Category category() {
        return categories.save(Category.builder().name("Cat-" + SEQ.incrementAndGet()).build());
    }

    private Book book(String price, int stock, Category category) {
        Author author = authors.save(Author.builder().name("Author " + SEQ.incrementAndGet()).build());
        return books.save(Book.builder().title("Book " + SEQ.incrementAndGet()).format(Book.Format.PAPERBACK)
                .language("English").price(new BigDecimal(price)).stock(stock).author(author)
                .categories(new HashSet<>(Set.of(category))).build());
    }

    private String register() throws Exception {
        String email = "user" + SEQ.incrementAndGet() + "@example.com";
        String json = mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(
                                Map.of("name", "Test User", "email", email, "password", "password123"))))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return JsonPath.read(json, "$.token");
    }

    private long createAddress(String token) throws Exception {
        Map<String, String> address = Map.of("firstName", "Asha", "lastName", "Rao", "addressLine", "12 MG Road",
                "email", "asha@example.com", "city", "Bengaluru", "pinCode", "560001", "phone", "9876543210",
                "state", "Karnataka");
        String json = send(post("/api/addresses"), token, address).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(json, "$.id")).longValue();
    }

    /** Adds the book to the cart, creates an order and pays it; returns the order id. */
    private int buy(String token, Book book, int quantity) throws Exception {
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

    private Map<String, String> cardPayment(String card, String expiry) {
        return Map.of("method", "CREDIT_CARD", "cardNumber", card, "nameOnCard", "Asha Rao", "cvv", "123",
                "expiry", expiry);
    }

    private ResultActions send(org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder request,
                               String token, Object body) throws Exception {
        request.header("Authorization", "Bearer " + token);
        if (body != null) {
            request.contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(body));
        }
        return mvc.perform(request);
    }
}

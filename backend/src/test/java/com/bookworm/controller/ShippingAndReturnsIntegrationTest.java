package com.bookworm.controller;

import com.bookworm.entity.Book;
import com.bookworm.entity.Coupon;
import com.bookworm.entity.OrderReturn;
import com.bookworm.entity.PurchaseOrder;
import com.bookworm.entity.Shipment;
import com.bookworm.entity.User;
import com.bookworm.payment.GatewayResult;
import com.bookworm.repository.ReturnRepository;
import com.bookworm.repository.ShipmentRepository;
import com.bookworm.service.CarrierService;
import com.bookworm.service.ReturnService;
import com.bookworm.shipping.MockCarrier;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.ApplicationContext;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doCallRealMethod;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Modify order, shipments and returns: the rules of the approved spec (docs/openapi.yaml). */
class ShippingAndReturnsIntegrationTest extends ApiTestSupport {

    @Autowired CarrierService carrier;
    @Autowired ReturnService returnService;
    @Autowired ShipmentRepository shipments;
    @Autowired ReturnRepository returns;
    @Autowired ApplicationContext context;

    @BeforeEach
    void ensureCoupon() {
        coupons.findByCodeIgnoreCase("SAVE100").orElseGet(() -> coupons.save(Coupon.builder()
                .code("SAVE100").discountAmount(new BigDecimal("100")).minOrderValue(new BigDecimal("400"))
                .expiresOn(LocalDate.now().plusYears(1)).build()));
    }

    // ---------- shipments ----------

    @Test
    void ebookOnlyOrderHasNoShipment_mixedOrderShipsOnlyThePhysicalBooks() throws Exception {
        String token = register();
        Book ebook = ebook("90", 5);
        Book paper = book("300", 5, category());

        int ebookOrder = paidOrder(token, null, ebook, 1);
        send(get("/api/orders/" + ebookOrder + "/shipments"), token, null)
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
        send(get("/api/orders/" + ebookOrder), token, null).andExpect(jsonPath("$.shipmentStatus").doesNotExist());

        int mixed = paidOrder(token, null, ebook, 1, paper, 2);
        send(get("/api/orders/" + mixed + "/shipments"), token, null)
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].type").value("FORWARD"))
                .andExpect(jsonPath("$[0].status").value("CREATED"))
                .andExpect(jsonPath("$[0].items.length()").value(1))
                .andExpect(jsonPath("$[0].items[0].bookId").value(paper.getId()))
                .andExpect(jsonPath("$[0].items[0].quantity").value(2));
        send(get("/api/orders/" + mixed), token, null).andExpect(jsonPath("$.shipmentStatus").value("CREATED"));
    }

    @Test
    void customersCannotSetShipmentStatus_andTheMockCarrierIsOffByDefault() throws Exception {
        String token = register();
        int orderId = paidOrder(token, null, book("300", 5, category()), 1);

        send(post("/api/orders/" + orderId + "/shipments"), token, Map.of("status", "DELIVERED"))
                .andExpect(status().isMethodNotAllowed());
        send(put("/api/orders/" + orderId + "/shipments/1"), token, Map.of("status", "DELIVERED"))
                .andExpect(status().is4xxClientError());
        assertThat(forwardShipment(orderId).getStatus()).isEqualTo(Shipment.Status.CREATED);

        assertThat(context.getBeanNamesForType(MockCarrier.class)).isEmpty();
        ApplicationContextRunner runner = new ApplicationContextRunner()
                .withUserConfiguration(MockCarrier.class)
                .withBean(CarrierService.class, () -> Mockito.mock(CarrierService.class));
        runner.run(ctx -> assertThat(ctx).doesNotHaveBean(MockCarrier.class));
        runner.withPropertyValues("app.shipping.mock-carrier.enabled=true",
                        "app.shipping.mock-carrier.tick-ms=3600000")
                .run(ctx -> assertThat(ctx).hasSingleBean(MockCarrier.class));
    }

    // ---------- cancel rules ----------

    @Test
    void cancel_isBlockedOnceShipped_forTheWholeMixedOrder_butEbookOnlyOrdersCanStillBeCancelled() throws Exception {
        String token = register();
        Book ebook = ebook("90", 5);
        Book paper = book("300", 5, category());
        int mixed = paidOrder(token, null, ebook, 1, paper, 1);
        int ebookOnly = paidOrder(token, null, ebook, 1);
        int early = paidOrder(token, null, paper, 1);

        // PACKED: the parcel has not left yet, so cancelling is still fine (and cancels the shipment).
        carrier.advance(forwardShipment(early).getId());
        send(get("/api/orders/" + early), token, null).andExpect(jsonPath("$.cancellable").value(true));
        send(post("/api/orders/" + early + "/cancel"), token, null)
                .andExpect(status().isOk()).andExpect(jsonPath("$.shipmentStatus").value("CANCELLED"));

        // SHIPPED: the whole order (ebook included) can no longer be cancelled.
        carrier.advance(forwardShipment(mixed).getId());
        carrier.advance(forwardShipment(mixed).getId());
        assertThat(forwardShipment(mixed).getStatus()).isEqualTo(Shipment.Status.SHIPPED);
        send(get("/api/orders/" + mixed), token, null).andExpect(jsonPath("$.cancellable").value(false));
        send(post("/api/orders/" + mixed + "/cancel"), token, null).andExpect(status().isConflict());
        assertThat(orders.findById((long) mixed).orElseThrow().getStatus()).isEqualTo(PurchaseOrder.Status.CONFIRMED);

        // No physical shipment: only the 48-hour rule applies.
        send(post("/api/orders/" + ebookOnly + "/cancel"), token, null)
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("CANCELLED"));
    }

    // ---------- modify order ----------

    @Test
    void modifyOrder_replacesLinesAndReprices_onlyWhilePendingAndOnlyForTheOwner() throws Exception {
        String token = register();
        Book first = book("300", 5, category());
        Book second = book("150", 5, category());
        long addressId = createAddress(token);
        int orderId = pendingOrder(token, first, false);

        send(put("/api/orders/" + orderId), token, modify(addressId, "SAVE100", false, line(first, 2), line(second, 1)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(2))
                .andExpect(jsonPath("$.pricing.subtotal").value(750.0))
                .andExpect(jsonPath("$.pricing.tax").value(90.0))
                .andExpect(jsonPath("$.pricing.deliveryCharge").value(0.0))
                .andExpect(jsonPath("$.pricing.couponDiscount").value(100.0))
                .andExpect(jsonPath("$.pricing.total").value(740.0))
                .andExpect(jsonPath("$.pointsEarned").value(7))
                .andExpect(jsonPath("$.modifiable").value(true));

        send(put("/api/orders/" + orderId), token, modify(addressId, null, false, line(first, 1), line(first, 1)))
                .andExpect(status().isBadRequest());
        send(put("/api/orders/" + orderId), token, modify(addressId, null, false, line(first, 99)))
                .andExpect(status().isBadRequest());
        send(put("/api/orders/" + orderId), token, modify(addressId, null, false, line(first, 6)))
                .andExpect(status().isConflict());

        send(put("/api/orders/" + orderId), register(), modify(addressId, null, false, line(first, 1)))
                .andExpect(status().isNotFound());

        send(post("/api/orders/" + orderId + "/payments"), token, cardPayment(VALID_CARD, "12/2099"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.amount").value(740.0));
        send(put("/api/orders/" + orderId), token, modify(addressId, null, false, line(first, 1)))
                .andExpect(status().isConflict());
        send(get("/api/orders/" + orderId), token, null).andExpect(jsonPath("$.modifiable").value(false));
    }

    @Test
    void modifyWhilePaymentIsInProgress_waitsForThePayment_andIsRejected() throws Exception {
        String token = register();
        Book book = book("300", 5, category());
        long addressId = createAddress(token);
        int orderId = pendingOrder(token, book, false);

        // While the card is being charged (the order row is locked), the customer modifies the same order.
        AtomicReference<CompletableFuture<Integer>> modifyStatus = new AtomicReference<>();
        doAnswer(call -> {
            modifyStatus.set(CompletableFuture.supplyAsync(() -> {
                try {
                    return send(put("/api/orders/" + orderId), token, modify(addressId, null, false, line(book, 2)))
                            .andReturn().getResponse().getStatus();
                } catch (Exception ex) {
                    throw new IllegalStateException(ex);
                }
            }));
            Thread.sleep(300); // give the modify time to reach the locked order
            return call.callRealMethod();
        }).when(gateway).charge(any(), any(), any());

        send(post("/api/orders/" + orderId + "/payments"), token, cardPayment(VALID_CARD, "12/2099"))
                .andExpect(status().isOk());

        // The modify had to wait for the payment and then found the order already paid.
        assertThat(modifyStatus.get().join()).isEqualTo(409);
        verify(gateway, times(1)).charge(any(), any(), any());
        verify(gateway, never()).refund(anyString(), any());
        send(get("/api/orders/" + orderId), token, null)
                .andExpect(jsonPath("$.status").value("CONFIRMED"))
                .andExpect(jsonPath("$.items[0].quantity").value(1));
        assertThat(stock(book)).isEqualTo(4);
    }

    // ---------- returns: rules ----------

    @Test
    void returnRules_deliveryWindowEbooksAndQuantities() throws Exception {
        String token = register();
        Book ebook = ebook("90", 5);
        Book paper = book("300", 5, category());
        int orderId = paidOrder(token, null, ebook, 1, paper, 2);

        send(post("/api/orders/" + orderId + "/returns"), token, returnBody("CHANGED_MIND", line(paper, 1)))
                .andExpect(status().isConflict()); // not delivered yet
        send(post("/api/orders/999999/returns"), token, returnBody("CHANGED_MIND", line(paper, 1)))
                .andExpect(status().isNotFound());

        deliver(orderId);
        send(get("/api/orders/" + orderId), token, null)
                .andExpect(jsonPath("$.shipmentStatus").value("DELIVERED"))
                .andExpect(jsonPath("$.returnableUntil").exists());

        send(post("/api/orders/" + orderId + "/returns"), token, returnBody("CHANGED_MIND", line(ebook, 1)))
                .andExpect(status().isBadRequest());
        send(post("/api/orders/" + orderId + "/returns"), token, returnBody("CHANGED_MIND", line(paper, 3)))
                .andExpect(status().isBadRequest());
        send(post("/api/orders/" + orderId + "/returns"), token,
                returnBody("CHANGED_MIND", line(paper, 1), line(paper, 1))).andExpect(status().isBadRequest());
        send(post("/api/orders/" + orderId + "/returns"), token,
                returnBody("CHANGED_MIND", line(book("100", 1, category()), 1))).andExpect(status().isNotFound());
        send(post("/api/orders/" + orderId + "/returns"), register(), returnBody("CHANGED_MIND", line(paper, 1)))
                .andExpect(status().isNotFound());

        send(post("/api/orders/" + orderId + "/returns"), token, returnBody("CHANGED_MIND", line(paper, 2)))
                .andExpect(status().isCreated());
        send(post("/api/orders/" + orderId + "/returns"), token, returnBody("CHANGED_MIND", line(paper, 1)))
                .andExpect(status().isBadRequest()); // everything is already on its way back
    }

    @Test
    void returnWindowStartsAtTheDeliveryTimestamp_notAtPayment() throws Exception {
        String token = register();
        Book paper = book("300", 9, category());
        int orderId = paidOrder(token, null, paper, 3);
        deliver(orderId);

        // Paid 30 days ago, delivered 8 days ago: outside the window.
        PurchaseOrder order = orders.findById((long) orderId).orElseThrow();
        order.setPaidAt(Instant.now().minus(30, ChronoUnit.DAYS));
        orders.save(order);
        setDeliveredAt(orderId, Instant.now().minus(8, ChronoUnit.DAYS));
        send(post("/api/orders/" + orderId + "/returns"), token, returnBody("DAMAGED", line(paper, 1)))
                .andExpect(status().isConflict());

        // Same payment date, delivered 6 days ago: inside the window.
        Instant deliveredAt = Instant.now().minus(6, ChronoUnit.DAYS);
        setDeliveredAt(orderId, deliveredAt);
        send(post("/api/orders/" + orderId + "/returns"), token, returnBody("DAMAGED", line(paper, 1)))
                .andExpect(status().isCreated());
        String until = JsonPath.read(send(get("/api/orders/" + orderId), token, null)
                .andReturn().getResponse().getContentAsString(), "$.returnableUntil");
        assertThat(Instant.parse(until)).isCloseTo(deliveredAt.plus(7, ChronoUnit.DAYS), within(1, ChronoUnit.SECONDS));
    }

    // ---------- returns: lifecycle, refunds, points ----------

    @Test
    void returnStatusIsVisibleAtEveryStep_andStockIsRestoredOnce() throws Exception {
        String token = register();
        Book paper = book("300", 5, category());
        int orderId = paidOrder(token, null, paper, 2);
        deliver(orderId);

        int returnId = requestReturn(token, orderId, "CHANGED_MIND", line(paper, 2));
        assertReturn(token, orderId, "REQUESTED", "RETURN_REQUESTED");
        assertThat(stock(paper)).isEqualTo(3);

        carrier.advance(returnShipment(returnId).getId());
        assertReturn(token, orderId, "PICKED_UP", "RETURN_PICKED_UP");
        carrier.advance(returnShipment(returnId).getId());
        assertReturn(token, orderId, "IN_TRANSIT", "RETURN_IN_TRANSIT");
        assertThat(stock(paper)).isEqualTo(3); // nothing is restocked before the parcel arrives

        // Received; the refund is attempted right away and succeeds, so the return reads REFUNDED.
        carrier.advance(returnShipment(returnId).getId());
        assertReturn(token, orderId, "REFUNDED", "RETURN_RECEIVED");
        assertThat(stock(paper)).isEqualTo(5);

        carrier.advance(returnShipment(returnId).getId()); // terminal: nothing happens
        assertThat(stock(paper)).isEqualTo(5);
        verify(gateway, times(1)).refund(anyString(), any());
    }

    @Test
    void damagedCopiesAreNotRestocked() throws Exception {
        String token = register();
        Book paper = book("300", 5, category());
        int orderId = paidOrder(token, null, paper, 2);
        deliver(orderId);
        int returnId = requestReturn(token, orderId, "DAMAGED", line(paper, 2));
        receive(returnId);
        assertThat(stock(paper)).isEqualTo(3);
        assertThat(books.findById(paper.getId()).orElseThrow().getCopiesSold()).isZero();
    }

    @Test
    void refundExcludesTheDeliveryCharge() throws Exception {
        String token = register();
        Book paper = book("200", 5, category()); // 200 + 24 tax + 40 delivery = 264 paid
        int orderId = paidOrder(token, null, paper, 1);
        deliver(orderId);

        int returnId = requestReturn(token, orderId, "WRONG_ITEM", line(paper, 1));
        send(get("/api/orders/" + orderId + "/returns"), token, null)
                .andExpect(jsonPath("$[0].refundAmount").value(224.0));
        receive(returnId);

        verify(gateway).refund(anyString(), eq(new BigDecimal("224.00")));
        send(get("/api/orders/" + orderId + "/returns"), token, null)
                .andExpect(jsonPath("$[0].status").value("REFUNDED"))
                .andExpect(jsonPath("$[0].refundReference").value(org.hamcrest.Matchers.startsWith("mock_rfd_")));
    }

    @Test
    void partialReturns_neverRefundMoreThanWasPaidForTheItems_andTheLastOneTakesTheRounding() throws Exception {
        String token = register();
        Book paper = book("150", 5, category());
        // 450 + 54 tax + 40 delivery - 100 coupon = 444 paid; without the delivery charge 404 can be refunded.
        int orderId = paidOrder(token, "SAVE100", paper, 3);
        deliver(orderId);
        setPoints(token, 0); // the 4 earned points were spent elsewhere: reversing must never go below zero

        List<BigDecimal> refunds = new ArrayList<>();
        for (int i = 0; i < 3; i++) {
            int returnId = requestReturn(token, orderId, "CHANGED_MIND", line(paper, 1));
            receive(returnId);
            refunds.add(returns.findById((long) returnId).orElseThrow().getRefundAmount());
        }
        assertThat(refunds).containsExactly(new BigDecimal("134.67"), new BigDecimal("134.67"),
                new BigDecimal("134.66"));
        assertThat(refunds.stream().reduce(BigDecimal.ZERO, BigDecimal::add)).isEqualByComparingTo("404.00");
        send(get("/api/users/me"), token, null).andExpect(jsonPath("$.giftPoints").value(0));
        assertThat(stock(paper)).isEqualTo(5);
    }

    @Test
    void returningRestoresRedeemedPoints_andReversesEarnedPoints() throws Exception {
        String token = register();
        Book paper = book("300", 5, category());
        setPoints(token, 50);
        int orderId = paidOrderRedeeming(token, paper, 2); // 600 + 72 tax - 50 points = 622 paid, 6 points earned
        send(get("/api/users/me"), token, null).andExpect(jsonPath("$.giftPoints").value(6));
        deliver(orderId);

        int returnId = requestReturn(token, orderId, "CHANGED_MIND", line(paper, 2));
        send(get("/api/orders/" + orderId + "/returns"), token, null)
                .andExpect(jsonPath("$[0].pointsRestored").value(50))
                .andExpect(jsonPath("$[0].pointsReversed").value(6))
                .andExpect(jsonPath("$[0].refundAmount").value(622.0)); // delivery was free, so all of it
        receive(returnId);
        send(get("/api/users/me"), token, null).andExpect(jsonPath("$.giftPoints").value(50));
    }

    // ---------- returns: failures and concurrency ----------

    @Test
    void failedRefund_isRetryable_andNeverRestocksOrAdjustsPointsTwice() throws Exception {
        String token = register();
        Book paper = book("300", 5, category());
        int orderId = paidOrder(token, null, paper, 2); // earns 6 points
        deliver(orderId);
        int returnId = requestReturn(token, orderId, "CHANGED_MIND", line(paper, 2));

        doReturn(GatewayResult.declined("bank unavailable")).when(gateway).refund(anyString(), any());
        receive(returnId);

        send(get("/api/orders/" + orderId + "/returns"), token, null)
                .andExpect(jsonPath("$[0].status").value("REFUND_FAILED"))
                .andExpect(jsonPath("$[0].refundAttempts").value(1))
                .andExpect(jsonPath("$[0].lastRefundError").value("bank unavailable"))
                .andExpect(jsonPath("$[0].shipment.status").value("RETURN_RECEIVED"));
        assertThat(stock(paper)).isEqualTo(5);
        send(get("/api/users/me"), token, null).andExpect(jsonPath("$.giftPoints").value(0));

        // Still declined: stays retryable and nothing else moves.
        send(post("/api/orders/" + orderId + "/returns/" + returnId + "/retry-refund"), token, null)
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("REFUND_FAILED"))
                .andExpect(jsonPath("$.refundAttempts").value(2));

        doCallRealMethod().when(gateway).refund(anyString(), any());
        send(post("/api/orders/" + orderId + "/returns/" + returnId + "/retry-refund"), token, null)
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("REFUNDED"))
                .andExpect(jsonPath("$.refundAttempts").value(3))
                .andExpect(jsonPath("$.lastRefundError").doesNotExist());
        assertThat(stock(paper)).isEqualTo(5);
        send(get("/api/users/me"), token, null).andExpect(jsonPath("$.giftPoints").value(0));

        // Already refunded: a further retry is rejected and the gateway is not called again.
        send(post("/api/orders/" + orderId + "/returns/" + returnId + "/retry-refund"), token, null)
                .andExpect(status().isConflict());
        send(post("/api/orders/" + orderId + "/returns/" + returnId + "/retry-refund"), register(), null)
                .andExpect(status().isNotFound());
        verify(gateway, times(3)).refund(anyString(), any());
    }

    @Test
    void attemptRefund_retriesAFailedRefundWithoutTouchingStock() throws Exception {
        String token = register();
        Book paper = book("300", 5, category());
        int orderId = paidOrder(token, null, paper, 1);
        deliver(orderId);
        int returnId = requestReturn(token, orderId, "CHANGED_MIND", line(paper, 1));
        doReturn(GatewayResult.declined("down")).when(gateway).refund(anyString(), any());
        receive(returnId);
        assertThat(returns.findById((long) returnId).orElseThrow().getStatus()).isEqualTo(OrderReturn.Status.REFUND_FAILED);

        // This is what each tick of the carrier does for failed refunds.
        doCallRealMethod().when(gateway).refund(anyString(), any());
        returnService.attemptRefund((long) returnId);
        assertThat(returns.findById((long) returnId).orElseThrow().getStatus()).isEqualTo(OrderReturn.Status.REFUNDED);
        assertThat(stock(paper)).isEqualTo(5);
    }

    @Test
    void twoSimultaneousReturnRequests_cannotReturnMoreCopiesThanWereBought() throws Exception {
        String token = register();
        Book paper = book("300", 5, category());
        int orderId = paidOrder(token, null, paper, 2);
        deliver(orderId);

        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Integer>> results = new ArrayList<>();
        for (int i = 0; i < 2; i++) {
            Callable<Integer> request = () -> {
                start.await();
                return send(post("/api/orders/" + orderId + "/returns"), token,
                        returnBody("CHANGED_MIND", line(paper, 2))).andReturn().getResponse().getStatus();
            };
            results.add(pool.submit(request));
        }
        start.countDown();
        List<Integer> codes = new ArrayList<>();
        for (Future<Integer> result : results) {
            codes.add(result.get());
        }
        pool.shutdown();

        assertThat(codes).containsExactlyInAnyOrder(201, 400);
        List<Integer> quantities = JsonPath.read(send(get("/api/orders/" + orderId + "/returns"), token, null)
                .andReturn().getResponse().getContentAsString(), "$[*].items[*].quantity");
        assertThat(quantities).containsExactly(2);
    }

    // ---------- helpers ----------

    private Book ebook(String price, int stock) {
        Book book = book(price, stock, category());
        book.setFormat(Book.Format.EBOOK);
        return books.save(book);
    }

    private Map<String, Object> line(Book book, int quantity) {
        return Map.of("bookId", book.getId(), "quantity", quantity);
    }

    @SafeVarargs
    private Map<String, Object> modify(long addressId, String coupon, boolean redeem, Map<String, Object>... lines) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("addressId", addressId);
        body.put("items", List.of(lines));
        body.put("couponCode", coupon);
        body.put("redeemGiftPoints", redeem);
        return body;
    }

    @SafeVarargs
    private Map<String, Object> returnBody(String reason, Map<String, Object>... lines) {
        return Map.of("reason", reason, "items", List.of(lines));
    }

    /** Buys {@code book, quantity} pairs (optionally with a coupon) and returns the paid order id. */
    private int paidOrder(String token, String coupon, Object... bookAndQuantity) throws Exception {
        long addressId = createAddress(token);
        for (int i = 0; i < bookAndQuantity.length; i += 2) {
            send(post("/api/cart/items"), token,
                    Map.of("bookId", ((Book) bookAndQuantity[i]).getId(), "quantity", bookAndQuantity[i + 1]))
                    .andExpect(status().isCreated());
        }
        return payOrder(token, createOrderWith(token, addressId, coupon, false));
    }

    private int paidOrderRedeeming(String token, Book book, int quantity) throws Exception {
        long addressId = createAddress(token);
        send(post("/api/cart/items"), token, Map.of("bookId", book.getId(), "quantity", quantity))
                .andExpect(status().isCreated());
        return payOrder(token, createOrderWith(token, addressId, null, true));
    }

    private int createOrderWith(String token, long addressId, String coupon, boolean redeem) throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("addressId", addressId);
        body.put("couponCode", coupon);
        body.put("redeemGiftPoints", redeem);
        String json = send(post("/api/orders"), token, body).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(json, "$.id");
    }

    private int payOrder(String token, int orderId) throws Exception {
        send(post("/api/orders/" + orderId + "/payments"), token, cardPayment(VALID_CARD, "12/2099"))
                .andExpect(status().isOk());
        return orderId;
    }

    private Shipment forwardShipment(int orderId) {
        return shipments.findByOrderAndType(orders.findById((long) orderId).orElseThrow(), Shipment.Type.FORWARD)
                .orElseThrow();
    }

    private Shipment returnShipment(int returnId) {
        return shipments.findByOrderReturnId((long) returnId).orElseThrow();
    }

    /** The carrier moves the forward shipment CREATED -> PACKED -> SHIPPED -> OUT_FOR_DELIVERY -> DELIVERED. */
    private void deliver(int orderId) {
        Long shipmentId = forwardShipment(orderId).getId();
        for (int i = 0; i < 4; i++) {
            carrier.advance(shipmentId);
        }
        assertThat(forwardShipment(orderId).getStatus()).isEqualTo(Shipment.Status.DELIVERED);
    }

    private void setDeliveredAt(int orderId, Instant deliveredAt) {
        Shipment shipment = forwardShipment(orderId);
        shipment.setDeliveredAt(deliveredAt);
        shipments.save(shipment);
    }

    /** RETURN_REQUESTED -> RETURN_PICKED_UP -> RETURN_IN_TRANSIT -> RETURN_RECEIVED (then the refund is attempted). */
    private void receive(int returnId) {
        Long shipmentId = returnShipment(returnId).getId();
        for (int i = 0; i < 3; i++) {
            carrier.advance(shipmentId);
        }
    }

    @SafeVarargs
    private int requestReturn(String token, int orderId, String reason, Map<String, Object>... lines) throws Exception {
        String json = send(post("/api/orders/" + orderId + "/returns"), token, returnBody(reason, lines))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.status").value("REQUESTED"))
                .andExpect(jsonPath("$.shipment.type").value("RETURN"))
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(json, "$.id")).intValue();
    }

    private void assertReturn(String token, int orderId, String returnStatus, String shipmentStatus) throws Exception {
        send(get("/api/orders/" + orderId + "/returns"), token, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].status").value(returnStatus))
                .andExpect(jsonPath("$[0].shipment.status").value(shipmentStatus));
    }

    private int stock(Book book) {
        return books.findById(book.getId()).orElseThrow().getStock();
    }

    private void setPoints(String token, int points) throws Exception {
        long userId = ((Number) JsonPath.read(send(get("/api/users/me"), token, null)
                .andReturn().getResponse().getContentAsString(), "$.id")).longValue();
        User user = users.findById(userId).orElseThrow();
        user.setGiftPoints(points);
        users.save(user);
    }
}

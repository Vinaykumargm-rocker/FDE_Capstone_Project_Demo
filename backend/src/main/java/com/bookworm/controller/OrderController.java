package com.bookworm.controller;

import com.bookworm.dto.CartDtos.CartResponse;
import com.bookworm.dto.OrderDtos.CreateOrderRequest;
import com.bookworm.dto.OrderDtos.OrderResponse;
import com.bookworm.dto.OrderDtos.PaymentRequest;
import com.bookworm.dto.OrderDtos.PaymentResponse;
import com.bookworm.dto.ShippingDtos.ModifyOrderRequest;
import com.bookworm.entity.User;
import com.bookworm.service.OrderService;
import com.bookworm.service.PaymentService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/orders")
@RequiredArgsConstructor
@Tag(name = "Orders & Payment")
public class OrderController {

    private final OrderService orderService;
    private final PaymentService paymentService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public OrderResponse create(@AuthenticationPrincipal User user, @Valid @RequestBody CreateOrderRequest request) {
        return orderService.create(user, request);
    }

    @GetMapping
    public List<OrderResponse> history(@AuthenticationPrincipal User user) {
        return orderService.history(user);
    }

    @GetMapping("/{id}")
    public OrderResponse get(@AuthenticationPrincipal User user, @PathVariable Long id) {
        return orderService.get(user, id);
    }

    @PutMapping("/{id}")
    public OrderResponse modifyOrder(@AuthenticationPrincipal User user, @PathVariable Long id,
                                @Valid @RequestBody ModifyOrderRequest request) {
        return orderService.modify(user, id, request);
    }

    @PostMapping("/{id}/payments")
    public PaymentResponse pay(@AuthenticationPrincipal User user, @PathVariable Long id,
                               @Valid @RequestBody PaymentRequest request) {
        return paymentService.pay(user, id, request);
    }

    @PostMapping("/{id}/cancel")
    public OrderResponse cancel(@AuthenticationPrincipal User user, @PathVariable Long id) {
        return orderService.cancel(user, id);
    }

    @PostMapping("/{id}/buy-again")
    public CartResponse buyAgain(@AuthenticationPrincipal User user, @PathVariable Long id) {
        return orderService.buyAgain(user, id);
    }
}

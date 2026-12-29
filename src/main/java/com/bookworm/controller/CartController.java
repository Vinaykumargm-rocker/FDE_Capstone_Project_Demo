package com.bookworm.controller;

import com.bookworm.dto.CartDtos.CartItemRequest;
import com.bookworm.dto.CartDtos.CartResponse;
import com.bookworm.dto.CartDtos.QuantityRequest;
import com.bookworm.entity.User;
import com.bookworm.service.CartService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/cart")
@RequiredArgsConstructor
@Tag(name = "Cart")
public class CartController {

    private final CartService cartService;

    /** Optional couponCode / redeemGiftPoints preview the Grand Total panel without changing anything. */
    @GetMapping
    public CartResponse get(@AuthenticationPrincipal User user,
                            @RequestParam(required = false) String couponCode,
                            @RequestParam(defaultValue = "false") boolean redeemGiftPoints) {
        return cartService.getCart(user, couponCode, redeemGiftPoints);
    }

    @PostMapping("/items")
    @ResponseStatus(HttpStatus.CREATED)
    public CartResponse add(@AuthenticationPrincipal User user, @Valid @RequestBody CartItemRequest request) {
        return cartService.addItem(user, request);
    }

    @PutMapping("/items/{bookId}")
    public CartResponse update(@AuthenticationPrincipal User user, @PathVariable Long bookId,
                               @Valid @RequestBody QuantityRequest request) {
        return cartService.updateQuantity(user, bookId, request.quantity());
    }

    @DeleteMapping("/items/{bookId}")
    public CartResponse remove(@AuthenticationPrincipal User user, @PathVariable Long bookId) {
        return cartService.removeItem(user, bookId);
    }

    @DeleteMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void clear(@AuthenticationPrincipal User user) {
        cartService.clear(user);
    }
}

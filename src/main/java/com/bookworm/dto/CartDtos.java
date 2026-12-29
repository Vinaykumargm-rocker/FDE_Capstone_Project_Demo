package com.bookworm.dto;

import com.bookworm.dto.BookDtos.BookSummary;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.util.List;

public final class CartDtos {

    private CartDtos() {
    }

    public record CartItemRequest(
            @NotNull(message = "bookId is required") Long bookId,
            @Min(value = 1, message = "quantity must be between 1 and 10")
            @Max(value = 10, message = "quantity must be between 1 and 10") int quantity) {
    }

    public record QuantityRequest(
            @Min(value = 1, message = "quantity must be between 1 and 10")
            @Max(value = 10, message = "quantity must be between 1 and 10") int quantity) {
    }

    public record CartItemResponse(BookSummary book, int quantity, BigDecimal lineTotal) {
    }

    /** Grand-total panel of the cart screen. */
    public record PriceBreakdown(BigDecimal subtotal, BigDecimal tax, BigDecimal deliveryCharge,
                                 String couponCode, BigDecimal couponDiscount,
                                 int pointsRedeemed, BigDecimal pointsDiscount, BigDecimal total) {
    }

    public record CartResponse(List<CartItemResponse> items, int itemCount, PriceBreakdown pricing) {
    }
}

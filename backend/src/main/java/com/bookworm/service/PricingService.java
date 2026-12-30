package com.bookworm.service;

import com.bookworm.dto.CartDtos.PriceBreakdown;
import com.bookworm.entity.CartItem;
import com.bookworm.entity.Coupon;
import com.bookworm.exception.BadRequestException;
import com.bookworm.repository.CouponRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;

/**
 * Single place for price rules: 12% tax, flat delivery charge below the free-delivery threshold,
 * flat-amount coupons and gift points (1 point = Rs. 1).
 */
@Service
@RequiredArgsConstructor
public class PricingService {

    public static final BigDecimal TAX_RATE = new BigDecimal("0.12");
    public static final BigDecimal FREE_DELIVERY_THRESHOLD = new BigDecimal("500");
    public static final BigDecimal DELIVERY_CHARGE = new BigDecimal("40");

    private final CouponRepository couponRepository;

    public BigDecimal subtotal(List<CartItem> items) {
        return items.stream()
                .map(i -> i.getBook().getPrice().multiply(BigDecimal.valueOf(i.getQuantity())))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public PriceBreakdown calculate(BigDecimal subtotal, String couponCode, boolean redeemPoints,
                                    int availablePoints) {
        BigDecimal tax = subtotal.multiply(TAX_RATE).setScale(2, RoundingMode.HALF_UP);
        boolean freeDelivery = subtotal.signum() == 0 || subtotal.compareTo(FREE_DELIVERY_THRESHOLD) >= 0;
        BigDecimal delivery = freeDelivery ? BigDecimal.ZERO.setScale(2) : DELIVERY_CHARGE.setScale(2);

        String appliedCode = null;
        BigDecimal couponDiscount = BigDecimal.ZERO.setScale(2);
        if (couponCode != null && !couponCode.isBlank()) {
            Coupon coupon = couponRepository.findByCodeIgnoreCase(couponCode.trim())
                    .orElseThrow(() -> new BadRequestException("Invalid coupon code"));
            validate(coupon, subtotal);
            appliedCode = coupon.getCode();
            couponDiscount = coupon.getDiscountAmount().min(subtotal).setScale(2, RoundingMode.HALF_UP);
        }

        BigDecimal payable = subtotal.add(tax).add(delivery).subtract(couponDiscount);
        int pointsRedeemed = 0;
        if (redeemPoints) {
            pointsRedeemed = Math.max(0, Math.min(availablePoints, payable.setScale(0, RoundingMode.DOWN).intValue()));
        }
        BigDecimal pointsDiscount = BigDecimal.valueOf(pointsRedeemed).setScale(2);
        BigDecimal total = payable.subtract(pointsDiscount);

        return new PriceBreakdown(subtotal.setScale(2, RoundingMode.HALF_UP), tax, delivery, appliedCode,
                couponDiscount, pointsRedeemed, pointsDiscount, total);
    }

    private void validate(Coupon coupon, BigDecimal subtotal) {
        if (!coupon.isActive()) {
            throw new BadRequestException("Coupon is not active");
        }
        if (coupon.getExpiresOn() != null && coupon.getExpiresOn().isBefore(LocalDate.now())) {
            throw new BadRequestException("Coupon has expired");
        }
        if (subtotal.compareTo(coupon.getMinOrderValue()) < 0) {
            throw new BadRequestException("Coupon requires a minimum order value of " + coupon.getMinOrderValue());
        }
    }
}

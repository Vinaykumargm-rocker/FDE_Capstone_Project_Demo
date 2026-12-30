package com.bookworm.service;

import com.bookworm.dto.CartDtos.PriceBreakdown;
import com.bookworm.entity.Coupon;
import com.bookworm.exception.BadRequestException;
import com.bookworm.repository.CouponRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PricingServiceTest {

    @Mock
    CouponRepository couponRepository;

    @InjectMocks
    PricingService pricingService;

    private Coupon coupon(String minOrder, boolean active, LocalDate expiresOn) {
        return Coupon.builder().code("SAVE100").discountAmount(new BigDecimal("100"))
                .minOrderValue(new BigDecimal(minOrder)).active(active).expiresOn(expiresOn).build();
    }

    @Test
    void addsTwelvePercentTaxAndFreeDeliveryAtOrAboveThreshold() {
        PriceBreakdown p = pricingService.calculate(new BigDecimal("508"), null, false, 0);

        assertThat(p.subtotal()).isEqualByComparingTo("508.00");
        assertThat(p.tax()).isEqualByComparingTo("60.96");
        assertThat(p.deliveryCharge()).isEqualByComparingTo("0");
        assertThat(p.total()).isEqualByComparingTo("568.96");
    }

    @Test
    void chargesDeliveryBelowThreshold() {
        PriceBreakdown p = pricingService.calculate(new BigDecimal("200"), null, false, 0);

        assertThat(p.deliveryCharge()).isEqualByComparingTo("40");
        assertThat(p.total()).isEqualByComparingTo("264.00");
    }

    @Test
    void appliesCouponAndGiftPoints() {
        when(couponRepository.findByCodeIgnoreCase("save100"))
                .thenReturn(Optional.of(coupon("400", true, LocalDate.now().plusDays(1))));

        PriceBreakdown p = pricingService.calculate(new BigDecimal("600"), "save100", true, 50);

        assertThat(p.couponCode()).isEqualTo("SAVE100");
        assertThat(p.couponDiscount()).isEqualByComparingTo("100");
        assertThat(p.pointsRedeemed()).isEqualTo(50);
        assertThat(p.total()).isEqualByComparingTo("522.00"); // 600 + 72 - 100 - 50
    }

    @Test
    void neverRedeemsMorePointsThanThePayableAmount() {
        PriceBreakdown p = pricingService.calculate(new BigDecimal("100"), null, true, 10_000);

        assertThat(p.pointsRedeemed()).isEqualTo(152); // 100 + 12 tax + 40 delivery
        assertThat(p.total()).isEqualByComparingTo("0");
    }

    @Test
    void rejectsUnknownExpiredAndBelowMinimumCoupons() {
        when(couponRepository.findByCodeIgnoreCase("NOPE")).thenReturn(Optional.empty());
        when(couponRepository.findByCodeIgnoreCase("OLD"))
                .thenReturn(Optional.of(coupon("0", true, LocalDate.now().minusDays(1))));
        when(couponRepository.findByCodeIgnoreCase("BIG"))
                .thenReturn(Optional.of(coupon("1000", true, null)));

        assertThatThrownBy(() -> pricingService.calculate(new BigDecimal("600"), "NOPE", false, 0))
                .isInstanceOf(BadRequestException.class).hasMessage("Invalid coupon code");
        assertThatThrownBy(() -> pricingService.calculate(new BigDecimal("600"), "OLD", false, 0))
                .isInstanceOf(BadRequestException.class).hasMessage("Coupon has expired");
        assertThatThrownBy(() -> pricingService.calculate(new BigDecimal("600"), "BIG", false, 0))
                .isInstanceOf(BadRequestException.class).hasMessageContaining("minimum order value");
    }
}

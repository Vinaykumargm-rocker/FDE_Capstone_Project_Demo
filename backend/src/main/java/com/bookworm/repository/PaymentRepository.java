package com.bookworm.repository;

import com.bookworm.entity.Payment;
import com.bookworm.entity.PurchaseOrder;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface PaymentRepository extends JpaRepository<Payment, Long> {
    Optional<Payment> findByOrder(PurchaseOrder order);
}

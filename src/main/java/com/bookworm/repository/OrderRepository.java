package com.bookworm.repository;

import com.bookworm.entity.PurchaseOrder;
import com.bookworm.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface OrderRepository extends JpaRepository<PurchaseOrder, Long> {
    List<PurchaseOrder> findByUserOrderByCreatedAtDesc(User user);

    Optional<PurchaseOrder> findByIdAndUser(Long id, User user);
}

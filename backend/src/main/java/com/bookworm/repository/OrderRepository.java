package com.bookworm.repository;

import com.bookworm.entity.PurchaseOrder;
import com.bookworm.entity.User;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface OrderRepository extends JpaRepository<PurchaseOrder, Long> {
    List<PurchaseOrder> findByUserOrderByCreatedAtDesc(User user);

    Optional<PurchaseOrder> findByIdAndUser(Long id, User user);

    /** Bumps the order version on commit, so a payment that read the order earlier fails its own version check. */
    @Lock(LockModeType.OPTIMISTIC_FORCE_INCREMENT)
    @Query("select o from PurchaseOrder o where o.id = :id and o.user = :user")
    Optional<PurchaseOrder> findForModification(@Param("id") Long id, @Param("user") User user);

    /** Row lock held for the whole payment: a second payment (or a modify) of the same order waits, then sees the new state. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from PurchaseOrder o where o.id = :id and o.user = :user")
    Optional<PurchaseOrder> findForPayment(@Param("id") Long id, @Param("user") User user);

    /** Row lock: concurrent return requests for the same order are processed one after another. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from PurchaseOrder o where o.id = :id and o.user = :user")
    Optional<PurchaseOrder> findForReturn(@Param("id") Long id, @Param("user") User user);
}

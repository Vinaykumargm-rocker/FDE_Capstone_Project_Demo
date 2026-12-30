package com.bookworm.repository;

import com.bookworm.entity.OrderReturn;
import com.bookworm.entity.PurchaseOrder;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ReturnRepository extends JpaRepository<OrderReturn, Long> {

    List<OrderReturn> findByOrderOrderByIdAsc(PurchaseOrder order);

    List<OrderReturn> findByStatus(OrderReturn.Status status);

    /** Row lock: receipt and refund of one return never run twice at the same time. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from OrderReturn r where r.id = :id")
    Optional<OrderReturn> findForUpdate(@Param("id") Long id);
}

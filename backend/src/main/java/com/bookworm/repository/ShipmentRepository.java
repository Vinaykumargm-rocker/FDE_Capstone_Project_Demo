package com.bookworm.repository;

import com.bookworm.entity.PurchaseOrder;
import com.bookworm.entity.Shipment;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface ShipmentRepository extends JpaRepository<Shipment, Long> {

    List<Shipment> findByOrderOrderByIdAsc(PurchaseOrder order);

    Optional<Shipment> findByOrderAndType(PurchaseOrder order, Shipment.Type type);

    Optional<Shipment> findByOrderReturnId(Long returnId);

    List<Shipment> findByStatusIn(Collection<Shipment.Status> statuses);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from Shipment s where s.id = :id")
    Optional<Shipment> findForUpdate(@Param("id") Long id);
}

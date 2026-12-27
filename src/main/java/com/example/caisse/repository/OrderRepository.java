package com.example.caisse.repository;

import com.example.caisse.models.Order;
import com.example.caisse.models.OrderStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface OrderRepository extends JpaRepository<Order, Long> {

    // true if this table has an order with this status
    boolean existsByCafeTableIdAndStatus(Long cafeTableId, OrderStatus status);

    // The same question, but without looking at one order (used by update)
    boolean existsByCafeTableIdAndStatusAndIdNot(Long cafeTableId, OrderStatus status, Long id);

    // true if this table has at least one order
    boolean existsByCafeTableId(Long cafeTableId);
}

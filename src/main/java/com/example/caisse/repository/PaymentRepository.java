package com.example.caisse.repository;

import com.example.caisse.models.Payment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

// All the payments: cash and card
@Repository
public interface PaymentRepository extends JpaRepository<Payment, Long> {

    List<Payment> findByOrderId(Long orderId);

    // true if this order has at least one payment
    boolean existsByOrderId(Long orderId);
}

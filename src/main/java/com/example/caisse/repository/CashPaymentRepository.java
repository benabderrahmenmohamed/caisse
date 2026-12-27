package com.example.caisse.repository;

import com.example.caisse.models.CashPayment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

// Only the CASH payments: Hibernate adds "where type = 'CASH'"
@Repository
public interface CashPaymentRepository extends JpaRepository<CashPayment, Long> {

    List<CashPayment> findByCashSessionId(Long cashSessionId);
}

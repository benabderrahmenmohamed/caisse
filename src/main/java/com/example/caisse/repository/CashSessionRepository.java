package com.example.caisse.repository;

import com.example.caisse.models.CashSession;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface CashSessionRepository extends JpaRepository<CashSession, Long> {

    // true if this user has an open session (closedAt is null)
    boolean existsByUserIdAndClosedAtIsNull(Long userId);

    // true if this user has at least one session
    boolean existsByUserId(Long userId);
}

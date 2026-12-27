package com.example.caisse.repository;

import com.example.caisse.models.CafeTable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface CafeTableRepository extends JpaRepository<CafeTable, Long> {

    // true if a table already has this number
    boolean existsByNumber(Integer number);

    // true if ANOTHER table (not this id) already has this number
    boolean existsByNumberAndIdNot(Integer number, Long id);
}

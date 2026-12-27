package com.example.caisse.repository;

import com.example.caisse.models.Product;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface ProductRepository extends JpaRepository<Product, Long> {

    // true if at least one product is in this category
    boolean existsByCategoryId(Long categoryId);
}

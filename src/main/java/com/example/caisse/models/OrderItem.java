package com.example.caisse.models;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

@Entity
@Getter
@Setter
@NoArgsConstructor
public class OrderItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotNull
    @Positive
    private Integer quantity;

    // Price copied from the product when we order
    @Column(precision = 10, scale = 3, nullable = false)
    private BigDecimal unitPrice;

    @NotNull
    @ManyToOne
    @JoinColumn(name = "id_order")
    private Order order;

    @NotNull
    @ManyToOne
    @JoinColumn(name = "id_product")
    private Product product;
}

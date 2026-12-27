package com.example.caisse.models;

import jakarta.persistence.Column;
import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

@Entity
@DiscriminatorValue("CASH")
@Getter
@Setter
@NoArgsConstructor
public class CashPayment extends Payment {

    // What the client gives (example: a 20 dinar note)
    @NotNull
    @Positive
    @Digits(integer = 7, fraction = 3)
    @Column(precision = 10, scale = 3)
    private BigDecimal amountGiven;

    // Calculated by the server
    @Column(precision = 10, scale = 3)
    private BigDecimal changeReturned;
}

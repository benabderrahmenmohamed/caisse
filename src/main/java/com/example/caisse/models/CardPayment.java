package com.example.caisse.models;

import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;
import jakarta.validation.constraints.NotBlank;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@DiscriminatorValue("CARD")
@Getter
@Setter
@NoArgsConstructor
public class CardPayment extends Payment {

    // The number printed by the card machine (never the card number)
    @NotBlank
    private String authorizationNumber;
}

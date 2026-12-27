package com.example.caisse.models;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Getter
@Setter
@NoArgsConstructor
public class CashSession {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private LocalDateTime openedAt;

    // null = the session is still open
    private LocalDateTime closedAt;

    // Money in the drawer at the beginning
    @NotNull
    @PositiveOrZero
    @Digits(integer = 7, fraction = 3)
    @Column(precision = 10, scale = 3)
    private BigDecimal openingAmount;

    // Money counted by hand at the end
    @Column(precision = 10, scale = 3)
    private BigDecimal countedAmount;

    // The user of the token, never the one of the request
    @ManyToOne
    @JoinColumn(name = "id_user", nullable = false)
    private User user;

    @JsonIgnore
    @OneToMany(mappedBy = "cashSession")
    private List<Payment> payments = new ArrayList<>();
}

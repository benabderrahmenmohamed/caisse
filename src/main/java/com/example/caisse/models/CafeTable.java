package com.example.caisse.models;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;

@Entity
@Getter
@Setter
@NoArgsConstructor
public class CafeTable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // The number that the waiter sees on the table (it is not the id)
    @NotNull
    @Positive
    @Column(unique = true)
    private Integer number;

    @NotNull
    @Positive
    private Integer seats;

    @JsonIgnore
    @OneToMany(mappedBy = "cafeTable")
    private List<Order> orders = new ArrayList<>();
}

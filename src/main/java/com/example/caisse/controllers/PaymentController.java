package com.example.caisse.controllers;

import com.example.caisse.models.CardPayment;
import com.example.caisse.models.CashPayment;
import com.example.caisse.models.Payment;
import com.example.caisse.services.PaymentService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/payment")
public class PaymentController {

    @Autowired
    private PaymentService paymentService;

    @PostMapping("/cash")
    public ResponseEntity<Payment> payByCash(@Valid @RequestBody CashPayment payment, Authentication authentication) {
        return new ResponseEntity<>(paymentService.payByCash(payment, authentication.getName()), HttpStatus.CREATED);
    }

    @PostMapping("/card")
    public ResponseEntity<Payment> payByCard(@Valid @RequestBody CardPayment payment, Authentication authentication) {
        return new ResponseEntity<>(paymentService.payByCard(payment, authentication.getName()), HttpStatus.CREATED);
    }

    @GetMapping("/all")
    public ResponseEntity<List<Payment>> getAll() {
        return new ResponseEntity<>(paymentService.getAll(), HttpStatus.OK);
    }

    @GetMapping("/getone/{id}")
    public ResponseEntity<Payment> getById(@PathVariable Long id) {
        return new ResponseEntity<>(paymentService.getById(id), HttpStatus.OK);
    }
}

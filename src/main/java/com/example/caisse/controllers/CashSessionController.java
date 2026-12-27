package com.example.caisse.controllers;

import com.example.caisse.models.CashSession;
import com.example.caisse.services.CashSessionService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/cashsession")
public class CashSessionController {

    @Autowired
    private CashSessionService cashSessionService;

    // authentication = the user of the token, given by Spring Security
    @PostMapping("/open")
    public ResponseEntity<CashSession> open(@Valid @RequestBody CashSession cashSession, Authentication authentication) {
        return new ResponseEntity<>(cashSessionService.open(cashSession, authentication.getName()), HttpStatus.CREATED);
    }

    // No @Valid here: the request only contains countedAmount, and the service checks it
    @PutMapping("/close/{id}")
    public ResponseEntity<CashSession> close(@PathVariable Long id, @RequestBody CashSession cashSession,
                                             Authentication authentication) {
        CashSession closed = cashSessionService.close(id, cashSession.getCountedAmount(), authentication.getName());
        return new ResponseEntity<>(closed, HttpStatus.OK);
    }

    // Is there too much or not enough money in the drawer?
    @GetMapping("/summary/{id}")
    public ResponseEntity<Map<String, BigDecimal>> getSummary(@PathVariable Long id) {
        return new ResponseEntity<>(cashSessionService.getSummary(id), HttpStatus.OK);
    }

    @GetMapping("/all")
    public ResponseEntity<List<CashSession>> getAll() {
        return new ResponseEntity<>(cashSessionService.getAll(), HttpStatus.OK);
    }

    @GetMapping("/getone/{id}")
    public ResponseEntity<CashSession> getById(@PathVariable Long id) {
        return new ResponseEntity<>(cashSessionService.getById(id), HttpStatus.OK);
    }
}

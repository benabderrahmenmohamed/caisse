package com.example.caisse.controllers;

import com.example.caisse.models.Order;
import com.example.caisse.models.OrderItem;
import com.example.caisse.services.OrderService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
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
@RequestMapping("/order")
public class OrderController {

    @Autowired
    private OrderService orderService;

    // authentication = the user of the token, given by Spring Security
    @PostMapping("/save")
    public ResponseEntity<Order> create(@Valid @RequestBody Order order, Authentication authentication) {
        return new ResponseEntity<>(orderService.create(order, authentication.getName()), HttpStatus.CREATED);
    }

    @GetMapping("/all")
    public ResponseEntity<List<Order>> getAll() {
        return new ResponseEntity<>(orderService.getAll(), HttpStatus.OK);
    }

    @GetMapping("/getone/{id}")
    public ResponseEntity<Order> getById(@PathVariable Long id) {
        return new ResponseEntity<>(orderService.getById(id), HttpStatus.OK);
    }

    @PutMapping("/update/{id}")
    public ResponseEntity<Order> update(@PathVariable Long id, @Valid @RequestBody Order order) {
        return new ResponseEntity<>(orderService.update(id, order), HttpStatus.OK);
    }

    @DeleteMapping("/delete/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        orderService.delete(id);
        return new ResponseEntity<>(HttpStatus.NO_CONTENT);
    }

    @PutMapping("/cancel/{id}")
    public ResponseEntity<Order> cancel(@PathVariable Long id) {
        return new ResponseEntity<>(orderService.cancel(id), HttpStatus.OK);
    }

    // The products of one order
    @GetMapping("/items/{id}")
    public ResponseEntity<List<OrderItem>> getItems(@PathVariable Long id) {
        return new ResponseEntity<>(orderService.getItems(id), HttpStatus.OK);
    }

    @GetMapping("/total/{id}")
    public ResponseEntity<Map<String, BigDecimal>> getTotal(@PathVariable Long id) {
        return new ResponseEntity<>(Map.of("total", orderService.getTotal(id)), HttpStatus.OK);
    }
}

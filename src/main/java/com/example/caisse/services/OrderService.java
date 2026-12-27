package com.example.caisse.services;

import com.example.caisse.models.CafeTable;
import com.example.caisse.models.Order;
import com.example.caisse.models.OrderItem;
import com.example.caisse.models.OrderStatus;
import com.example.caisse.repository.OrderItemRepository;
import com.example.caisse.repository.OrderRepository;
import com.example.caisse.repository.PaymentRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Service
public class OrderService {

    @Autowired
    private OrderRepository orderRepository;

    @Autowired
    private OrderItemRepository orderItemRepository;

    @Autowired
    private PaymentRepository paymentRepository;

    @Autowired
    private CafeTableService cafeTableService;

    // Opens a new order for a table. waiter = the username of the token
    public Order create(Order order, String waiter) {
        CafeTable cafeTable = findCafeTable(order);
        if (orderRepository.existsByCafeTableIdAndStatus(cafeTable.getId(), OrderStatus.OPEN)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This table already has an open order: " + cafeTable.getId());
        }
        // The server chooses these values, never the client
        order.setId(null);
        order.setDate(LocalDateTime.now());
        order.setStatus(OrderStatus.OPEN);
        order.setWaiter(waiter);
        order.setCafeTable(cafeTable);
        return orderRepository.save(order);
    }

    public List<Order> getAll() {
        return orderRepository.findAll();
    }

    public Order getById(Long id) {
        return orderRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found: " + id));
    }

    // Moves the order to another table. The waiter stays the one who opened it
    public Order update(Long id, Order newData) {
        Order order = getById(id);
        checkOpen(order);
        CafeTable cafeTable = findCafeTable(newData);
        if (orderRepository.existsByCafeTableIdAndStatusAndIdNot(cafeTable.getId(), OrderStatus.OPEN, id)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This table already has an open order: " + cafeTable.getId());
        }
        order.setCafeTable(cafeTable);
        return orderRepository.save(order);
    }

    public Order cancel(Long id) {
        Order order = getById(id);
        checkOpen(order);
        checkNoPayment(order);
        order.setStatus(OrderStatus.CANCELLED);
        return orderRepository.save(order);
    }

    public void delete(Long id) {
        Order order = getById(id);
        checkOpen(order);
        checkNoPayment(order);
        orderRepository.delete(order);
    }

    public List<OrderItem> getItems(Long id) {
        getById(id);
        return orderItemRepository.findByOrderId(id);
    }

    // Total = sum of (unit price x quantity)
    public BigDecimal getTotal(Long id) {
        BigDecimal total = new BigDecimal("0.000");
        for (OrderItem item : getItems(id)) {
            BigDecimal quantity = BigDecimal.valueOf(item.getQuantity());
            total = total.add(item.getUnitPrice().multiply(quantity));
        }
        return total;
    }

    // A PAID or CANCELLED order can no longer be changed
    public void checkOpen(Order order) {
        if (order.getStatus() != OrderStatus.OPEN) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This order is " + order.getStatus() + ", it can no longer be changed");
        }
    }

    // The client already paid something: we can add products, but not remove them or cancel
    public void checkNoPayment(Order order) {
        if (paymentRepository.existsByOrderId(order.getId())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This order already has a payment: " + order.getId());
        }
    }

    // Called by PaymentService when everything is paid
    public void markAsPaid(Order order) {
        order.setStatus(OrderStatus.PAID);
        orderRepository.save(order);
    }

    private CafeTable findCafeTable(Order order) {
        Long cafeTableId = order.getCafeTable().getId();
        if (cafeTableId == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The table id is required");
        }
        return cafeTableService.getById(cafeTableId);
    }
}

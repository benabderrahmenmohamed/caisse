package com.example.caisse.services;

import com.example.caisse.models.CardPayment;
import com.example.caisse.models.CashPayment;
import com.example.caisse.models.CashSession;
import com.example.caisse.models.Order;
import com.example.caisse.models.Payment;
import com.example.caisse.repository.PaymentRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Service
public class PaymentService {

    @Autowired
    private PaymentRepository paymentRepository;

    @Autowired
    private OrderService orderService;

    @Autowired
    private CashSessionService cashSessionService;

    // @Transactional: the payment and the status of the order are saved together, or not at all
    @Transactional
    public Payment payByCash(CashPayment payment, String username) {
        BigDecimal change = payment.getAmountGiven().subtract(payment.getAmount());
        if (change.signum() < 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The amount given is too small");
        }
        payment.setAmountGiven(payment.getAmountGiven().setScale(3));
        payment.setChangeReturned(change.setScale(3));
        return pay(payment, username);
    }

    @Transactional
    public Payment payByCard(CardPayment payment, String username) {
        return pay(payment, username);
    }

    public List<Payment> getAll() {
        return paymentRepository.findAll();
    }

    public Payment getById(Long id) {
        return paymentRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Payment not found: " + id));
    }

    // The rules that are the same for cash and card
    private Payment pay(Payment payment, String username) {
        Long orderId = payment.getOrder().getId();
        Long cashSessionId = payment.getCashSession().getId();
        if (orderId == null || cashSessionId == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The order id and the cash session id are required");
        }

        CashSession cashSession = cashSessionService.getById(cashSessionId);
        cashSessionService.checkOwner(cashSession, username);
        cashSessionService.checkOpen(cashSession);
        Order order = orderService.getById(orderId);
        orderService.checkOpen(order);

        BigDecimal remaining = orderService.getTotal(orderId).subtract(getPaid(orderId));
        if (payment.getAmount().compareTo(remaining) > 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Payment too large, remaining: " + remaining);
        }

        payment.setId(null);
        payment.setDate(LocalDateTime.now());
        payment.setAmount(payment.getAmount().setScale(3));
        payment.setOrder(order);
        payment.setCashSession(cashSession);
        Payment saved = paymentRepository.save(payment);

        // Everything is paid: the order becomes PAID
        if (payment.getAmount().compareTo(remaining) == 0) {
            orderService.markAsPaid(order);
        }
        return saved;
    }

    // Sum of the payments already made for this order
    private BigDecimal getPaid(Long orderId) {
        BigDecimal paid = new BigDecimal("0.000");
        for (Payment payment : paymentRepository.findByOrderId(orderId)) {
            paid = paid.add(payment.getAmount());
        }
        return paid;
    }
}

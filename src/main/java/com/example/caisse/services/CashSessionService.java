package com.example.caisse.services;

import com.example.caisse.models.CashPayment;
import com.example.caisse.models.CashSession;
import com.example.caisse.models.User;
import com.example.caisse.repository.CashPaymentRepository;
import com.example.caisse.repository.CashSessionRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class CashSessionService {

    @Autowired
    private CashSessionRepository cashSessionRepository;

    @Autowired
    private CashPaymentRepository cashPaymentRepository;

    @Autowired
    private UserService userService;

    // username = the user of the token
    public CashSession open(CashSession cashSession, String username) {
        User user = userService.getByUsername(username);
        // Only one open session per user
        if (cashSessionRepository.existsByUserIdAndClosedAtIsNull(user.getId())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This user already has an open cash session: " + user.getUsername());
        }

        cashSession.setId(null);
        cashSession.setUser(user);
        cashSession.setOpenedAt(LocalDateTime.now());
        cashSession.setOpeningAmount(cashSession.getOpeningAmount().setScale(3));
        // These two values are only known when we close
        cashSession.setClosedAt(null);
        cashSession.setCountedAmount(null);
        return cashSessionRepository.save(cashSession);
    }

    public CashSession close(Long id, BigDecimal countedAmount, String username) {
        CashSession cashSession = getById(id);
        checkOwner(cashSession, username);
        checkOpen(cashSession);
        if (countedAmount == null || countedAmount.signum() < 0 || countedAmount.scale() > 3) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The counted amount must be 0 or more, with 3 decimals maximum");
        }
        cashSession.setCountedAmount(countedAmount.setScale(3));
        cashSession.setClosedAt(LocalDateTime.now());
        return cashSessionRepository.save(cashSession);
    }

    // expected = openingAmount + cash payments ; difference = countedAmount - expected
    public Map<String, BigDecimal> getSummary(Long id) {
        CashSession cashSession = getById(id);
        if (cashSession.getClosedAt() == null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Close this cash session first: " + id);
        }

        // The card payments are not in the drawer, so we do not count them
        BigDecimal cashPayments = new BigDecimal("0.000");
        for (CashPayment payment : cashPaymentRepository.findByCashSessionId(id)) {
            cashPayments = cashPayments.add(payment.getAmount());
        }
        BigDecimal expected = cashSession.getOpeningAmount().add(cashPayments);

        // LinkedHashMap keeps the order of the lines in the JSON
        Map<String, BigDecimal> summary = new LinkedHashMap<>();
        summary.put("openingAmount", cashSession.getOpeningAmount());
        summary.put("cashPayments", cashPayments);
        summary.put("expected", expected);
        summary.put("countedAmount", cashSession.getCountedAmount());
        summary.put("difference", cashSession.getCountedAmount().subtract(expected));
        return summary;
    }

    // A user can only use their own cash session
    public void checkOwner(CashSession cashSession, String username) {
        if (!cashSession.getUser().getUsername().equals(username)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "This is not your cash session: " + cashSession.getId());
        }
    }

    public void checkOpen(CashSession cashSession) {
        if (cashSession.getClosedAt() != null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This cash session is already closed: " + cashSession.getId());
        }
    }

    public List<CashSession> getAll() {
        return cashSessionRepository.findAll();
    }

    public CashSession getById(Long id) {
        return cashSessionRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Cash session not found: " + id));
    }
}

package com.example.caisse.services;

import com.example.caisse.models.CafeTable;
import com.example.caisse.repository.CafeTableRepository;
import com.example.caisse.repository.OrderRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
public class CafeTableService {

    @Autowired
    private CafeTableRepository cafeTableRepository;

    @Autowired
    private OrderRepository orderRepository;

    public CafeTable create(CafeTable cafeTable) {
        if (cafeTableRepository.existsByNumber(cafeTable.getNumber())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This table number already exists: " + cafeTable.getNumber());
        }
        // The database chooses the id, never the client
        cafeTable.setId(null);
        return cafeTableRepository.save(cafeTable);
    }

    public List<CafeTable> getAll() {
        return cafeTableRepository.findAll();
    }

    public CafeTable getById(Long id) {
        return cafeTableRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Table not found: " + id));
    }

    public CafeTable update(Long id, CafeTable newData) {
        CafeTable cafeTable = getById(id);
        if (cafeTableRepository.existsByNumberAndIdNot(newData.getNumber(), id)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This table number already exists: " + newData.getNumber());
        }
        cafeTable.setNumber(newData.getNumber());
        cafeTable.setSeats(newData.getSeats());
        return cafeTableRepository.save(cafeTable);
    }

    public void delete(Long id) {
        CafeTable cafeTable = getById(id);
        // We keep the tables of the old orders
        if (orderRepository.existsByCafeTableId(id)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This table already has orders: " + id);
        }
        cafeTableRepository.delete(cafeTable);
    }
}

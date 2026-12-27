package com.example.caisse.controllers;

import com.example.caisse.models.CafeTable;
import com.example.caisse.services.CafeTableService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/cafetable")
public class CafeTableController {

    @Autowired
    private CafeTableService cafeTableService;

    @PostMapping("/save")
    public ResponseEntity<CafeTable> create(@Valid @RequestBody CafeTable cafeTable) {
        return new ResponseEntity<>(cafeTableService.create(cafeTable), HttpStatus.CREATED);
    }

    @GetMapping("/all")
    public ResponseEntity<List<CafeTable>> getAll() {
        return new ResponseEntity<>(cafeTableService.getAll(), HttpStatus.OK);
    }

    @GetMapping("/getone/{id}")
    public ResponseEntity<CafeTable> getById(@PathVariable Long id) {
        return new ResponseEntity<>(cafeTableService.getById(id), HttpStatus.OK);
    }

    @PutMapping("/update/{id}")
    public ResponseEntity<CafeTable> update(@PathVariable Long id, @Valid @RequestBody CafeTable cafeTable) {
        return new ResponseEntity<>(cafeTableService.update(id, cafeTable), HttpStatus.OK);
    }

    @DeleteMapping("/delete/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        cafeTableService.delete(id);
        return new ResponseEntity<>(HttpStatus.NO_CONTENT);
    }
}

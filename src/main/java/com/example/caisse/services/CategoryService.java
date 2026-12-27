package com.example.caisse.services;

import com.example.caisse.models.Category;
import com.example.caisse.repository.CategoryRepository;
import com.example.caisse.repository.ProductRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
public class CategoryService {

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private ProductRepository productRepository;

    public Category create(Category category) {
        // The database chooses the id, never the client
        category.setId(null);
        return categoryRepository.save(category);
    }

    public List<Category> getAll() {
        return categoryRepository.findAll();
    }

    public Category getById(Long id) {
        // If the id does not exist, the client receives a 404
        return categoryRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Category not found: " + id));
    }

    public Category update(Long id, Category newData) {
        Category category = getById(id);
        category.setTitle(newData.getTitle());
        category.setDescription(newData.getDescription());
        return categoryRepository.save(category);
    }

    public void delete(Long id) {
        Category category = getById(id);
        // We never delete a part of the menu by mistake
        if (productRepository.existsByCategoryId(id)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This category still has products: " + id);
        }
        categoryRepository.delete(category);
    }
}

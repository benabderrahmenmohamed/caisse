package com.example.caisse.services;

import com.example.caisse.models.Category;
import com.example.caisse.models.Product;
import com.example.caisse.repository.OrderItemRepository;
import com.example.caisse.repository.ProductRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
public class ProductService {

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private OrderItemRepository orderItemRepository;

    @Autowired
    private CategoryService categoryService;

    public Product create(Product product) {
        product.setId(null);
        product.setPrice(product.getPrice().setScale(3));
        product.setCategory(findCategory(product));
        return productRepository.save(product);
    }

    public List<Product> getAll() {
        return productRepository.findAll();
    }

    public Product getById(Long id) {
        return productRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found: " + id));
    }

    public Product update(Long id, Product newData) {
        Product product = getById(id);
        product.setName(newData.getName());
        product.setPrice(newData.getPrice().setScale(3));
        product.setDescription(newData.getDescription());
        product.setAvailable(newData.isAvailable());
        product.setCategory(findCategory(newData));
        return productRepository.save(product);
    }

    public void delete(Long id) {
        Product product = getById(id);
        // We keep the products of the old orders. To stop selling one: available = false
        if (orderItemRepository.existsByProductId(id)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This product was already ordered: " + id);
        }
        productRepository.delete(product);
    }

    // The request only gives the id of the category: we read the real one in the database
    private Category findCategory(Product product) {
        Long categoryId = product.getCategory().getId();
        if (categoryId == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The category id is required");
        }
        return categoryService.getById(categoryId);
    }
}

package com.example.caisse.services;

import com.example.caisse.models.Order;
import com.example.caisse.models.OrderItem;
import com.example.caisse.models.Product;
import com.example.caisse.repository.OrderItemRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
public class OrderItemService {

    @Autowired
    private OrderItemRepository orderItemRepository;

    @Autowired
    private OrderService orderService;

    @Autowired
    private ProductService productService;

    // Adds a product to an order
    public OrderItem create(OrderItem item) {
        Long orderId = item.getOrder().getId();
        Long productId = item.getProduct().getId();
        if (orderId == null || productId == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The order id and the product id are required");
        }

        Order order = orderService.getById(orderId);
        orderService.checkOpen(order);

        Product product = productService.getById(productId);
        if (!product.isAvailable()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This product is not available: " + product.getName());
        }

        item.setId(null);
        item.setOrder(order);
        item.setProduct(product);
        // The price always comes from the database, never from the request
        item.setUnitPrice(product.getPrice());
        return orderItemRepository.save(item);
    }

    public List<OrderItem> getAll() {
        return orderItemRepository.findAll();
    }

    public OrderItem getById(Long id) {
        return orderItemRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Order item not found: " + id));
    }

    // Only the quantity can change. For another product: delete the item and add a new one
    public OrderItem update(Long id, OrderItem newData) {
        OrderItem item = getById(id);
        orderService.checkOpen(item.getOrder());
        orderService.checkNoPayment(item.getOrder());
        item.setQuantity(newData.getQuantity());
        return orderItemRepository.save(item);
    }

    public void delete(Long id) {
        OrderItem item = getById(id);
        orderService.checkOpen(item.getOrder());
        orderService.checkNoPayment(item.getOrder());
        orderItemRepository.delete(item);
    }
}

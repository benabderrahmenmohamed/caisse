package com.example.caisse;

import com.example.caisse.models.Category;
import com.example.caisse.models.Product;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class Step2ProductTest extends HttpTest {

    @Test
    void createProduct_returns201() throws Exception {
        Long categoryId = prepareCategory("Hot drinks");

        ResponseEntity<String> response = send("Create the product Espresso in Hot drinks",
                HttpMethod.POST, "/product/save", productJson("Espresso", "2.5", categoryId));

        assertEquals(HttpStatus.CREATED, response.getStatusCode());
        Product product = toProduct(response);
        assertEquals("Espresso", product.getName());
        assertEquals(new BigDecimal("2.500"), product.getPrice());
        assertTrue(product.isAvailable());
        // We sent only the id, and we receive the real category
        assertEquals("Hot drinks", product.getCategory().getTitle());
    }

    @Test
    void createProductInUnknownCategory_returns404() {
        ResponseEntity<String> response = send("ERROR CASE: the category does not exist",
                HttpMethod.POST, "/product/save", productJson("Ghost", "1.000", 9999L));

        assertEquals(HttpStatus.NOT_FOUND, response.getStatusCode());
        assertTrue(response.getBody().contains("Category not found: 9999"));
    }

    @Test
    void createProductWithoutCategory_returns400() {
        ResponseEntity<String> noCategory = send("ERROR CASE: no category",
                HttpMethod.POST, "/product/save", "{\"name\":\"Tea\",\"price\":1.500}");
        assertEquals(HttpStatus.BAD_REQUEST, noCategory.getStatusCode());

        ResponseEntity<String> noId = send("ERROR CASE: a category without id",
                HttpMethod.POST, "/product/save", "{\"name\":\"Tea\",\"price\":1.500,\"category\":{}}");
        assertEquals(HttpStatus.BAD_REQUEST, noId.getStatusCode());
    }

    @Test
    void createProductWithWrongPrice_returns400() throws Exception {
        Long categoryId = prepareCategory("Prices");

        ResponseEntity<String> negative = send("ERROR CASE: negative price",
                HttpMethod.POST, "/product/save", productJson("Tea", "-1.000", categoryId));
        assertEquals(HttpStatus.BAD_REQUEST, negative.getStatusCode());

        ResponseEntity<String> tooPrecise = send("ERROR CASE: 4 decimals, the dinar has only 3",
                HttpMethod.POST, "/product/save", productJson("Tea", "1.5001", categoryId));
        assertEquals(HttpStatus.BAD_REQUEST, tooPrecise.getStatusCode());
    }

    @Test
    void getAllProducts_returns200() throws Exception {
        Long categoryId = prepareCategory("Cakes");
        prepareProduct("Cheesecake", "7.500", categoryId);
        prepareProduct("Brownie", "5.000", categoryId);

        ResponseEntity<String> response = send("List all the products",
                HttpMethod.GET, "/product/all", null);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertTrue(response.getBody().contains("Cheesecake"));
        assertTrue(response.getBody().contains("Brownie"));
    }

    @Test
    void getCategory_doesNotShowItsProducts() throws Exception {
        Long categoryId = prepareCategory("Juices");
        prepareProduct("Orange juice", "4.000", categoryId);

        ResponseEntity<String> response = send("Read the category: no product list, so no infinite JSON",
                HttpMethod.GET, "/category/getone/" + categoryId, null);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertFalse(response.getBody().contains("products"));
    }

    @Test
    void getUnknownProduct_returns404() {
        ResponseEntity<String> response = send("ERROR CASE: read a product that does not exist",
                HttpMethod.GET, "/product/getone/9999", null);

        assertEquals(HttpStatus.NOT_FOUND, response.getStatusCode());
        assertTrue(response.getBody().contains("Product not found: 9999"));
    }

    @Test
    void updateProduct_returns200() throws Exception {
        Long oldCategoryId = prepareCategory("Drinks");
        Long newCategoryId = prepareCategory("Cold drinks");
        Long id = prepareProduct("Soda", "2.000", oldCategoryId);

        ResponseEntity<String> response = send("New price, not available any more, and another category",
                HttpMethod.PUT, "/product/update/" + id,
                "{\"name\":\"Soda\",\"price\":2.300,\"available\":false,\"category\":{\"id\":" + newCategoryId + "}}");
        assertEquals(HttpStatus.OK, response.getStatusCode());

        ResponseEntity<String> saved = send("Read it again, to check that the database changed",
                HttpMethod.GET, "/product/getone/" + id, null);
        Product product = toProduct(saved);
        assertEquals(new BigDecimal("2.300"), product.getPrice());
        assertFalse(product.isAvailable());
        assertEquals("Cold drinks", product.getCategory().getTitle());
    }

    @Test
    void deleteProduct_keepsItsCategory() throws Exception {
        Long categoryId = prepareCategory("Sandwiches");
        Long id = prepareProduct("Tuna sandwich", "6.000", categoryId);

        ResponseEntity<String> response = send("Delete the product",
                HttpMethod.DELETE, "/product/delete/" + id, null);
        assertEquals(HttpStatus.NO_CONTENT, response.getStatusCode());

        ResponseEntity<String> product = send("The product must not exist any more",
                HttpMethod.GET, "/product/getone/" + id, null);
        assertEquals(HttpStatus.NOT_FOUND, product.getStatusCode());

        ResponseEntity<String> category = send("The category must still exist",
                HttpMethod.GET, "/category/getone/" + categoryId, null);
        assertEquals(HttpStatus.OK, category.getStatusCode());
    }

    @Test
    void deleteCategoryWithProducts_returns409() throws Exception {
        Long categoryId = prepareCategory("Summer menu");
        Long id = prepareProduct("Lemonade", "3.500", categoryId);

        ResponseEntity<String> refused = send("ERROR CASE: delete a category that still has a product",
                HttpMethod.DELETE, "/category/delete/" + categoryId, null);
        assertEquals(HttpStatus.CONFLICT, refused.getStatusCode());

        ResponseEntity<String> product = send("The product must still exist",
                HttpMethod.GET, "/product/getone/" + id, null);
        assertEquals(HttpStatus.OK, product.getStatusCode());

        send("Delete the product first", HttpMethod.DELETE, "/product/delete/" + id, null);
        ResponseEntity<String> accepted = send("Now the category is empty: we can delete it",
                HttpMethod.DELETE, "/category/delete/" + categoryId, null);
        assertEquals(HttpStatus.NO_CONTENT, accepted.getStatusCode());
    }

    // ---------- Small tools for the tests ----------

    private Long prepareCategory(String title) throws Exception {
        ResponseEntity<String> response = send("Prepare the data: category " + title,
                HttpMethod.POST, "/category/save", "{\"title\":\"" + title + "\"}");
        return objectMapper.readValue(response.getBody(), Category.class).getId();
    }

    private Long prepareProduct(String name, String price, Long categoryId) throws Exception {
        ResponseEntity<String> response = send("Prepare the data: product " + name,
                HttpMethod.POST, "/product/save", productJson(name, price, categoryId));
        return toProduct(response).getId();
    }

    private String productJson(String name, String price, Long categoryId) {
        return "{\"name\":\"" + name + "\",\"price\":" + price + ",\"category\":{\"id\":" + categoryId + "}}";
    }

    private Product toProduct(ResponseEntity<String> response) throws Exception {
        return objectMapper.readValue(response.getBody(), Product.class);
    }
}

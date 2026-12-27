package com.example.caisse;

import com.example.caisse.models.CafeTable;
import com.example.caisse.models.Category;
import com.example.caisse.models.Order;
import com.example.caisse.models.OrderItem;
import com.example.caisse.models.OrderStatus;
import com.example.caisse.models.Product;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class Step4OrderTest extends HttpTest {

    @Test
    void openOrder_addProducts_seeTheTotal() throws Exception {
        Long tableId = prepareTable(401);
        Long espressoId = prepareProduct("Espresso", "2.500", true);
        Long cakeId = prepareProduct("Chocolate cake", "6.750", true);

        ResponseEntity<String> opened = send("Open an order for the table",
                HttpMethod.POST, "/order/save", orderJson(tableId));
        assertEquals(HttpStatus.CREATED, opened.getStatusCode());
        Order order = toOrder(opened);
        assertEquals(OrderStatus.OPEN, order.getStatus());
        assertEquals("tester", order.getWaiter());
        assertNotNull(order.getDate());

        checkTotal(order.getId(), "0.000");

        ResponseEntity<String> espresso = send("Add 2 espressos",
                HttpMethod.POST, "/orderitem/save", itemJson(order.getId(), espressoId, 2));
        assertEquals(HttpStatus.CREATED, espresso.getStatusCode());
        assertEquals(new BigDecimal("2.500"), toItem(espresso).getUnitPrice());

        ResponseEntity<String> cake = send("Add 1 chocolate cake",
                HttpMethod.POST, "/orderitem/save", itemJson(order.getId(), cakeId, 1));
        assertEquals(HttpStatus.CREATED, cake.getStatusCode());

        ResponseEntity<String> items = send("See the products of the order",
                HttpMethod.GET, "/order/items/" + order.getId(), null);
        assertEquals(2, objectMapper.readValue(items.getBody(), OrderItem[].class).length);

        // 2 x 2.500 + 1 x 6.750 = 11.750
        checkTotal(order.getId(), "11.750");
    }

    @Test
    void changeQuantityAndDeleteItem_changesTheTotal() throws Exception {
        Long orderId = prepareOrder(402);
        Long productId = prepareProduct("Tea", "1.500", true);
        Long itemId = prepareItem(orderId, productId, 1);

        ResponseEntity<String> updated = send("Change the quantity to 3",
                HttpMethod.PUT, "/orderitem/update/" + itemId, itemJson(orderId, productId, 3));
        assertEquals(HttpStatus.OK, updated.getStatusCode());
        checkTotal(orderId, "4.500");

        ResponseEntity<String> deleted = send("Remove the tea from the order",
                HttpMethod.DELETE, "/orderitem/delete/" + itemId, null);
        assertEquals(HttpStatus.NO_CONTENT, deleted.getStatusCode());
        checkTotal(orderId, "0.000");
    }

    @Test
    void secondOpenOrderOnTheSameTable_returns409() throws Exception {
        Long tableId = prepareTable(403);
        ResponseEntity<String> first = send("Open a first order",
                HttpMethod.POST, "/order/save", orderJson(tableId));
        Long firstId = toOrder(first).getId();

        ResponseEntity<String> second = send("ERROR CASE: open a second order on the same table",
                HttpMethod.POST, "/order/save", orderJson(tableId));
        assertEquals(HttpStatus.CONFLICT, second.getStatusCode());

        send("Cancel the first order", HttpMethod.PUT, "/order/cancel/" + firstId, null);
        ResponseEntity<String> third = send("The table is free again: open a new order",
                HttpMethod.POST, "/order/save", orderJson(tableId));
        assertEquals(HttpStatus.CREATED, third.getStatusCode());
    }

    @Test
    void priceInTheRequest_isIgnored() throws Exception {
        Long orderId = prepareOrder(404);
        Long productId = prepareProduct("Cappuccino", "3.500", true);

        ResponseEntity<String> response = send("Try to pay 0.001 for a cappuccino",
                HttpMethod.POST, "/orderitem/save",
                "{\"quantity\":1,\"unitPrice\":0.001,\"order\":{\"id\":" + orderId + "},\"product\":{\"id\":" + productId + "}}");

        assertEquals(HttpStatus.CREATED, response.getStatusCode());
        assertEquals(new BigDecimal("3.500"), toItem(response).getUnitPrice());
    }

    @Test
    void newProductPrice_doesNotChangeOldOrders() throws Exception {
        Long orderId = prepareOrder(405);
        Product product = createProduct("Orange juice", "4.000", true);
        prepareItem(orderId, product.getId(), 1);

        send("The admin changes the price of the product",
                HttpMethod.PUT, "/product/update/" + product.getId(),
                "{\"name\":\"Orange juice\",\"price\":5.000,\"category\":{\"id\":" + product.getCategory().getId() + "}}");

        checkTotal(orderId, "4.000");
    }

    @Test
    void unavailableProduct_returns409() throws Exception {
        Long orderId = prepareOrder(406);
        Long productId = prepareProduct("Strawberry juice", "4.500", false);

        ResponseEntity<String> response = send("ERROR CASE: order a product that is not available",
                HttpMethod.POST, "/orderitem/save", itemJson(orderId, productId, 1));

        assertEquals(HttpStatus.CONFLICT, response.getStatusCode());
        assertTrue(response.getBody().contains("This product is not available"));
    }

    @Test
    void cancelledOrder_canNoLongerBeChanged() throws Exception {
        Long tableId = prepareTable(407);
        Long orderId = toOrder(send("Open an order",
                HttpMethod.POST, "/order/save", orderJson(tableId))).getId();
        Long productId = prepareProduct("Water", "1.000", true);
        Long itemId = prepareItem(orderId, productId, 1);

        ResponseEntity<String> cancelled = send("Cancel the order",
                HttpMethod.PUT, "/order/cancel/" + orderId, null);
        assertEquals(OrderStatus.CANCELLED, toOrder(cancelled).getStatus());

        ResponseEntity<String> add = send("ERROR CASE: add a product to a cancelled order",
                HttpMethod.POST, "/orderitem/save", itemJson(orderId, productId, 1));
        assertEquals(HttpStatus.CONFLICT, add.getStatusCode());

        ResponseEntity<String> change = send("ERROR CASE: change a quantity in a cancelled order",
                HttpMethod.PUT, "/orderitem/update/" + itemId, itemJson(orderId, productId, 5));
        assertEquals(HttpStatus.CONFLICT, change.getStatusCode());

        ResponseEntity<String> remove = send("ERROR CASE: remove a product from a cancelled order",
                HttpMethod.DELETE, "/orderitem/delete/" + itemId, null);
        assertEquals(HttpStatus.CONFLICT, remove.getStatusCode());

        ResponseEntity<String> update = send("ERROR CASE: move a cancelled order",
                HttpMethod.PUT, "/order/update/" + orderId, orderJson(tableId));
        assertEquals(HttpStatus.CONFLICT, update.getStatusCode());

        ResponseEntity<String> delete = send("ERROR CASE: delete a cancelled order",
                HttpMethod.DELETE, "/order/delete/" + orderId, null);
        assertEquals(HttpStatus.CONFLICT, delete.getStatusCode());
    }

    @Test
    void moveOrderToAnotherTable() throws Exception {
        Long orderId = prepareOrder(408);
        Long freeTableId = prepareTable(409);
        Long busyTableId = prepareTable(410);
        send("Open an order on table 410", HttpMethod.POST, "/order/save", orderJson(busyTableId));

        ResponseEntity<String> moved = send("Move the order to the free table 409",
                HttpMethod.PUT, "/order/update/" + orderId, orderJson(freeTableId));
        assertEquals(HttpStatus.OK, moved.getStatusCode());
        assertEquals(409, toOrder(moved).getCafeTable().getNumber());

        ResponseEntity<String> refused = send("ERROR CASE: move it to table 410, already busy",
                HttpMethod.PUT, "/order/update/" + orderId, orderJson(busyTableId));
        assertEquals(HttpStatus.CONFLICT, refused.getStatusCode());
    }

    @Test
    void deleteOpenOrder_deletesItsItems() throws Exception {
        Long orderId = prepareOrder(411);
        Long itemId = prepareItem(orderId, prepareProduct("Croissant", "1.800", true), 2);

        ResponseEntity<String> response = send("Delete the open order",
                HttpMethod.DELETE, "/order/delete/" + orderId, null);
        assertEquals(HttpStatus.NO_CONTENT, response.getStatusCode());

        ResponseEntity<String> item = send("Its item must be deleted too",
                HttpMethod.GET, "/orderitem/getone/" + itemId, null);
        assertEquals(HttpStatus.NOT_FOUND, item.getStatusCode());
    }

    @Test
    void deleteOrderedProductOrUsedTable_returns409() throws Exception {
        Long tableId = prepareTable(412);
        Long orderId = toOrder(send("Open an order",
                HttpMethod.POST, "/order/save", orderJson(tableId))).getId();
        Long productId = prepareProduct("Pancake", "5.500", true);
        prepareItem(orderId, productId, 1);

        ResponseEntity<String> product = send("ERROR CASE: delete a product that was ordered",
                HttpMethod.DELETE, "/product/delete/" + productId, null);
        assertEquals(HttpStatus.CONFLICT, product.getStatusCode());

        ResponseEntity<String> table = send("ERROR CASE: delete a table that has an order",
                HttpMethod.DELETE, "/cafetable/delete/" + tableId, null);
        assertEquals(HttpStatus.CONFLICT, table.getStatusCode());
    }

    @Test
    void wrongRequests_return400or404() throws Exception {
        Long orderId = prepareOrder(413);
        Long productId = prepareProduct("Mint tea", "2.000", true);

        ResponseEntity<String> zero = send("ERROR CASE: quantity 0",
                HttpMethod.POST, "/orderitem/save", itemJson(orderId, productId, 0));
        assertEquals(HttpStatus.BAD_REQUEST, zero.getStatusCode());

        ResponseEntity<String> noTable = send("ERROR CASE: open an order without a table",
                HttpMethod.POST, "/order/save", "{}");
        assertEquals(HttpStatus.BAD_REQUEST, noTable.getStatusCode());

        ResponseEntity<String> table = send("ERROR CASE: open an order on an unknown table",
                HttpMethod.POST, "/order/save", orderJson(9999L));
        assertEquals(HttpStatus.NOT_FOUND, table.getStatusCode());

        ResponseEntity<String> product = send("ERROR CASE: order an unknown product",
                HttpMethod.POST, "/orderitem/save", itemJson(orderId, 9999L, 1));
        assertEquals(HttpStatus.NOT_FOUND, product.getStatusCode());

        ResponseEntity<String> total = send("ERROR CASE: total of an unknown order",
                HttpMethod.GET, "/order/total/9999", null);
        assertEquals(HttpStatus.NOT_FOUND, total.getStatusCode());
    }

    // ---------- Small tools for the tests ----------

    private void checkTotal(Long orderId, String expected) {
        ResponseEntity<String> response = send("See the total (expected: " + expected + ")",
                HttpMethod.GET, "/order/total/" + orderId, null);
        assertEquals("{\"total\":" + expected + "}", response.getBody());
    }

    private Long prepareTable(int number) throws Exception {
        ResponseEntity<String> response = send("Prepare the data: table number " + number,
                HttpMethod.POST, "/cafetable/save", "{\"number\":" + number + ",\"seats\":4}");
        return objectMapper.readValue(response.getBody(), CafeTable.class).getId();
    }

    private Product createProduct(String name, String price, boolean available) throws Exception {
        ResponseEntity<String> category = send("Prepare the data: category for " + name,
                HttpMethod.POST, "/category/save", "{\"title\":\"Category of " + name + "\"}");
        Long categoryId = objectMapper.readValue(category.getBody(), Category.class).getId();

        ResponseEntity<String> response = send("Prepare the data: product " + name,
                HttpMethod.POST, "/product/save",
                "{\"name\":\"" + name + "\",\"price\":" + price + ",\"available\":" + available
                        + ",\"category\":{\"id\":" + categoryId + "}}");
        return objectMapper.readValue(response.getBody(), Product.class);
    }

    private Long prepareProduct(String name, String price, boolean available) throws Exception {
        return createProduct(name, price, available).getId();
    }

    private Long prepareOrder(int tableNumber) throws Exception {
        Long tableId = prepareTable(tableNumber);
        return toOrder(send("Prepare the data: an open order",
                HttpMethod.POST, "/order/save", orderJson(tableId))).getId();
    }

    private Long prepareItem(Long orderId, Long productId, int quantity) throws Exception {
        return toItem(send("Prepare the data: add the product to the order",
                HttpMethod.POST, "/orderitem/save", itemJson(orderId, productId, quantity))).getId();
    }

    private String orderJson(Long tableId) {
        return "{\"cafeTable\":{\"id\":" + tableId + "}}";
    }

    private String itemJson(Long orderId, Long productId, int quantity) {
        return "{\"quantity\":" + quantity + ",\"order\":{\"id\":" + orderId + "},\"product\":{\"id\":" + productId + "}}";
    }

    private Order toOrder(ResponseEntity<String> response) throws Exception {
        return objectMapper.readValue(response.getBody(), Order.class);
    }

    private OrderItem toItem(ResponseEntity<String> response) throws Exception {
        return objectMapper.readValue(response.getBody(), OrderItem.class);
    }
}

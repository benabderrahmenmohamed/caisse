package com.example.caisse;

import com.example.caisse.models.OrderStatus;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

// One full day in the cafe, from the morning to the evening
class Step8FullDayTest extends HttpTest {

    // The ids we need during the day
    private Long espressoId;
    private Long cakeId;
    private Long juiceId;
    private Long table1Id;
    private Long table2Id;
    private Long sessionId;
    private Long order1Id;
    private Long order2Id;

    @Test
    void fullDay() throws Exception {
        morning_theAdminPreparesTheCafe();
        morning_theCashierOpensTheSession();
        noon_theWaiterTakesTheOrders();
        afternoon_theClientsPay();
        evening_theCashierClosesTheSession();
        evening_theAdminChecksTheMoney();
    }

    private void morning_theAdminPreparesTheCafe() throws Exception {
        title("MORNING: the admin prepares the cafe");
        loginAsAdmin();
        assertEquals(HttpStatus.CREATED, signup("day_waiter", "\"ROLE_WAITER\"").getStatusCode());
        assertEquals(HttpStatus.CREATED, signup("day_cashier", "\"ROLE_CASHIER\"").getStatusCode());

        Long drinksId = create("Create the category Drinks", "/category/save", "{\"title\":\"Drinks\"}");
        Long dessertsId = create("Create the category Desserts", "/category/save", "{\"title\":\"Desserts\"}");
        espressoId = create("Create the product Espresso", "/product/save", productJson("Espresso", "2.500", true, drinksId));
        cakeId = create("Create the product Cake", "/product/save", productJson("Cake", "6.750", true, dessertsId));
        juiceId = create("Create the product Juice: not available today", "/product/save", productJson("Juice", "4.000", false, drinksId));
        table1Id = create("Create the table 801", "/cafetable/save", "{\"number\":801,\"seats\":4}");
        table2Id = create("Create the table 802", "/cafetable/save", "{\"number\":802,\"seats\":2}");
    }

    private void morning_theCashierOpensTheSession() throws Exception {
        title("MORNING: the cashier opens the session with 100 dinars");
        login("day_cashier", "test-password");
        sessionId = create("Open the cash session", "/cashsession/open", "{\"openingAmount\":100.000}");
    }

    private void noon_theWaiterTakesTheOrders() throws Exception {
        title("NOON: the waiter takes the orders");
        login("day_waiter", "test-password");

        order1Id = create("Table 801: open an order", "/order/save", orderJson(table1Id));
        create("Table 801: 2 espressos", "/orderitem/save", itemJson(order1Id, espressoId, 2));
        create("Table 801: 1 cake", "/orderitem/save", itemJson(order1Id, cakeId, 1));
        refused("Table 801: 1 juice, but it is not available", HttpStatus.CONFLICT,
                HttpMethod.POST, "/orderitem/save", itemJson(order1Id, juiceId, 1));
        checkTotal(order1Id, "11.750");

        Long cancelledId = create("Table 802: open an order", "/order/save", orderJson(table2Id));
        create("Table 802: 3 espressos", "/orderitem/save", itemJson(cancelledId, espressoId, 3));
        ResponseEntity<String> cancel = send("Table 802: the clients leave, cancel the order",
                HttpMethod.PUT, "/order/cancel/" + cancelledId, null);
        assertEquals(HttpStatus.OK, cancel.getStatusCode());

        order2Id = create("Table 802: new clients, new order", "/order/save", orderJson(table2Id));
        create("Table 802: 2 cakes", "/orderitem/save", itemJson(order2Id, cakeId, 2));
        checkTotal(order2Id, "13.500");

        refused("The waiter tries to change a price", HttpStatus.FORBIDDEN,
                HttpMethod.PUT, "/product/update/" + cakeId, productJson("Cake", "0.100", true, 1L));
    }

    private void afternoon_theClientsPay() throws Exception {
        title("AFTERNOON: the clients pay");
        login("day_cashier", "test-password");

        ResponseEntity<String> cash1 = send("Table 801: 5.000 in cash, with a 10 dinar note",
                HttpMethod.POST, "/payment/cash", cashJson("5.000", "10.000", order1Id));
        assertEquals(HttpStatus.CREATED, cash1.getStatusCode());
        assertTrue(cash1.getBody().contains("\"changeReturned\":5.000"));
        checkStatus(order1Id, OrderStatus.OPEN);

        refused("Table 801: 7.000 by card, but only 6.750 remains", HttpStatus.CONFLICT,
                HttpMethod.POST, "/payment/card", cardJson("7.000", order1Id));
        create("Table 801: 6.750 by card", "/payment/card", cardJson("6.750", order1Id));
        checkStatus(order1Id, OrderStatus.PAID);

        ResponseEntity<String> cash2 = send("Table 802: 13.500 in cash, with a 20 dinar note",
                HttpMethod.POST, "/payment/cash", cashJson("13.500", "20.000", order2Id));
        assertEquals(HttpStatus.CREATED, cash2.getStatusCode());
        assertTrue(cash2.getBody().contains("\"changeReturned\":6.500"));
        checkStatus(order2Id, OrderStatus.PAID);

        login("day_waiter", "test-password");
        refused("Table 801: add an espresso to the paid order", HttpStatus.CONFLICT,
                HttpMethod.POST, "/orderitem/save", itemJson(order1Id, espressoId, 1));
    }

    private void evening_theCashierClosesTheSession() throws Exception {
        title("EVENING: the cashier counts 118.000 dinars and closes the session");
        login("day_cashier", "test-password");
        ResponseEntity<String> closed = send("Close the cash session",
                HttpMethod.PUT, "/cashsession/close/" + sessionId, "{\"countedAmount\":118.000}");
        assertEquals(HttpStatus.OK, closed.getStatusCode());
    }

    private void evening_theAdminChecksTheMoney() throws Exception {
        title("EVENING: the admin checks the money");
        loginAsAdmin();

        // expected = 100.000 + 5.000 + 13.500 = 118.500 (the card payment is not in the drawer)
        ResponseEntity<String> summary = send("See the cash difference: 0.500 is missing",
                HttpMethod.GET, "/cashsession/summary/" + sessionId, null);
        assertEquals(HttpStatus.OK, summary.getStatusCode());
        assertEquals("{\"openingAmount\":100.000,\"cashPayments\":18.500,\"expected\":118.500,"
                + "\"countedAmount\":118.000,\"difference\":-0.500}", summary.getBody());
    }

    // ---------- Small tools for the test ----------

    private void title(String text) {
        System.out.println();
        System.out.println("========== " + text + " ==========");
    }

    // Sends a POST that must work (201) and returns the id
    private Long create(String action, String url, String json) throws Exception {
        ResponseEntity<String> response = send(action, HttpMethod.POST, url, json);
        assertEquals(HttpStatus.CREATED, response.getStatusCode());
        return objectMapper.readTree(response.getBody()).get("id").asLong();
    }

    // Sends a request that must be refused with this code
    private void refused(String action, HttpStatus expected, HttpMethod method, String url, String json) {
        ResponseEntity<String> response = send("REFUSED: " + action, method, url, json);
        assertEquals(expected, response.getStatusCode());
    }

    private void checkTotal(Long orderId, String expected) {
        ResponseEntity<String> response = send("See the total (expected: " + expected + ")",
                HttpMethod.GET, "/order/total/" + orderId, null);
        assertEquals("{\"total\":" + expected + "}", response.getBody());
    }

    private void checkStatus(Long orderId, OrderStatus expected) throws Exception {
        ResponseEntity<String> response = send("Check the order (expected: " + expected + ")",
                HttpMethod.GET, "/order/getone/" + orderId, null);
        JsonNode order = objectMapper.readTree(response.getBody());
        assertEquals(expected.name(), order.get("status").asText());
        assertEquals("day_waiter", order.get("waiter").asText());
    }

    private String productJson(String name, String price, boolean available, Long categoryId) {
        return "{\"name\":\"" + name + "\",\"price\":" + price + ",\"available\":" + available
                + ",\"category\":{\"id\":" + categoryId + "}}";
    }

    private String orderJson(Long tableId) {
        return "{\"cafeTable\":{\"id\":" + tableId + "}}";
    }

    private String itemJson(Long orderId, Long productId, int quantity) {
        return "{\"quantity\":" + quantity + ",\"order\":{\"id\":" + orderId + "},\"product\":{\"id\":" + productId + "}}";
    }

    private String cashJson(String amount, String amountGiven, Long orderId) {
        return "{\"amount\":" + amount + ",\"amountGiven\":" + amountGiven
                + ",\"order\":{\"id\":" + orderId + "},\"cashSession\":{\"id\":" + sessionId + "}}";
    }

    private String cardJson(String amount, Long orderId) {
        return "{\"amount\":" + amount + ",\"authorizationNumber\":\"AUTH-123\""
                + ",\"order\":{\"id\":" + orderId + "},\"cashSession\":{\"id\":" + sessionId + "}}";
    }
}

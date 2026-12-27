package com.example.caisse;

import com.example.caisse.models.CafeTable;
import com.example.caisse.models.CardPayment;
import com.example.caisse.models.CashPayment;
import com.example.caisse.models.CashSession;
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
import static org.junit.jupiter.api.Assertions.assertTrue;

class Step6PaymentTest extends HttpTest {

    @Test
    void severalPayments_thenTheOrderIsPaid() throws Exception {
        Long sessionId = prepareSession("pay_several");
        Long orderId = prepareOrder(601, "10.000", 2);

        ResponseEntity<String> cash = send("Total 20.000. First client pays 12.000 in cash with a 20 dinar note",
                HttpMethod.POST, "/payment/cash", cashJson("12", "20", orderId, sessionId));
        assertEquals(HttpStatus.CREATED, cash.getStatusCode());
        CashPayment cashPayment = objectMapper.readValue(cash.getBody(), CashPayment.class);
        assertEquals(new BigDecimal("12.000"), cashPayment.getAmount());
        assertEquals(new BigDecimal("8.000"), cashPayment.getChangeReturned());
        checkStatus(orderId, OrderStatus.OPEN);

        ResponseEntity<String> card = send("Second client pays the last 8.000 by card",
                HttpMethod.POST, "/payment/card", cardJson("8.000", orderId, sessionId));
        assertEquals(HttpStatus.CREATED, card.getStatusCode());
        assertEquals("AUTH-123", objectMapper.readValue(card.getBody(), CardPayment.class).getAuthorizationNumber());
        checkStatus(orderId, OrderStatus.PAID);

        ResponseEntity<String> all = send("List the payments: one cash, one card",
                HttpMethod.GET, "/payment/all", null);
        assertEquals(HttpStatus.OK, all.getStatusCode());
        assertTrue(all.getBody().contains("changeReturned"));
        assertTrue(all.getBody().contains("authorizationNumber"));
    }

    @Test
    void cashDifference_countsOnlyTheCashPayments() throws Exception {
        Long sessionId = prepareSession("pay_difference");
        Long orderId = prepareOrder(602, "10.000", 2);
        send("Pay 12.000 in cash", HttpMethod.POST, "/payment/cash", cashJson("12.000", "12.000", orderId, sessionId));
        send("Pay 8.000 by card", HttpMethod.POST, "/payment/card", cardJson("8.000", orderId, sessionId));

        ResponseEntity<String> tooEarly = send("ERROR CASE: ask for the difference before closing",
                HttpMethod.GET, "/cashsession/summary/" + sessionId, null);
        assertEquals(HttpStatus.CONFLICT, tooEarly.getStatusCode());

        send("Close the session: 111.500 dinars counted in the drawer",
                HttpMethod.PUT, "/cashsession/close/" + sessionId, "{\"countedAmount\":111.500}");

        // expected = 100.000 + 12.000 = 112.000 ; difference = 111.500 - 112.000 = -0.500
        ResponseEntity<String> summary = send("See the cash difference: 0.500 is missing",
                HttpMethod.GET, "/cashsession/summary/" + sessionId, null);
        assertEquals(HttpStatus.OK, summary.getStatusCode());
        assertEquals("{\"openingAmount\":100.000,\"cashPayments\":12.000,\"expected\":112.000,"
                + "\"countedAmount\":111.500,\"difference\":-0.500}", summary.getBody());
    }

    @Test
    void paymentTooLarge_returns409() throws Exception {
        Long sessionId = prepareSession("pay_large");
        Long orderId = prepareOrder(603, "10.000", 1);

        ResponseEntity<String> tooLarge = send("ERROR CASE: pay 10.001 for a total of 10.000",
                HttpMethod.POST, "/payment/card", cardJson("10.001", orderId, sessionId));
        assertEquals(HttpStatus.CONFLICT, tooLarge.getStatusCode());

        send("Pay 6.000", HttpMethod.POST, "/payment/card", cardJson("6.000", orderId, sessionId));
        ResponseEntity<String> second = send("ERROR CASE: pay 5.000, but only 4.000 remains",
                HttpMethod.POST, "/payment/card", cardJson("5.000", orderId, sessionId));
        assertEquals(HttpStatus.CONFLICT, second.getStatusCode());
        assertTrue(second.getBody().contains("remaining: 4.000"));
        checkStatus(orderId, OrderStatus.OPEN);
    }

    @Test
    void amountGivenTooSmall_returns400() throws Exception {
        Long sessionId = prepareSession("pay_small");
        Long orderId = prepareOrder(604, "10.000", 1);

        ResponseEntity<String> response = send("ERROR CASE: pay 10.000 with only 5.000",
                HttpMethod.POST, "/payment/cash", cashJson("10.000", "5.000", orderId, sessionId));

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertTrue(response.getBody().contains("The amount given is too small"));
        checkStatus(orderId, OrderStatus.OPEN);
    }

    @Test
    void changeInTheRequest_isIgnored() throws Exception {
        Long sessionId = prepareSession("pay_change");
        Long orderId = prepareOrder(605, "10.000", 1);

        ResponseEntity<String> response = send("Try to receive 999 dinars of change",
                HttpMethod.POST, "/payment/cash",
                "{\"amount\":10.000,\"amountGiven\":10.000,\"changeReturned\":999.000,"
                        + "\"order\":{\"id\":" + orderId + "},\"cashSession\":{\"id\":" + sessionId + "}}");

        assertEquals(HttpStatus.CREATED, response.getStatusCode());
        assertEquals(new BigDecimal("0.000"),
                objectMapper.readValue(response.getBody(), CashPayment.class).getChangeReturned());
    }

    @Test
    void paymentWithoutOpenSession_isRefused() throws Exception {
        Long sessionId = prepareSession("pay_closed");
        Long orderId = prepareOrder(606, "10.000", 1);
        send("Close the session", HttpMethod.PUT, "/cashsession/close/" + sessionId, "{\"countedAmount\":100.000}");

        ResponseEntity<String> closed = send("ERROR CASE: pay with a closed cash session",
                HttpMethod.POST, "/payment/card", cardJson("10.000", orderId, sessionId));
        assertEquals(HttpStatus.CONFLICT, closed.getStatusCode());

        ResponseEntity<String> none = send("ERROR CASE: pay without a cash session",
                HttpMethod.POST, "/payment/card",
                "{\"amount\":10.000,\"authorizationNumber\":\"AUTH-123\",\"order\":{\"id\":" + orderId + "}}");
        assertEquals(HttpStatus.BAD_REQUEST, none.getStatusCode());

        ResponseEntity<String> unknown = send("ERROR CASE: pay with an unknown cash session",
                HttpMethod.POST, "/payment/card", cardJson("10.000", orderId, 9999L));
        assertEquals(HttpStatus.NOT_FOUND, unknown.getStatusCode());
    }

    @Test
    void paidOrder_canNoLongerBeChanged() throws Exception {
        Long sessionId = prepareSession("pay_locked");
        Long orderId = prepareOrder(607, "10.000", 1);
        OrderItem item = firstItem(orderId);
        send("Pay everything", HttpMethod.POST, "/payment/card", cardJson("10.000", orderId, sessionId));
        checkStatus(orderId, OrderStatus.PAID);

        ResponseEntity<String> payAgain = send("ERROR CASE: pay a paid order again",
                HttpMethod.POST, "/payment/card", cardJson("1.000", orderId, sessionId));
        assertEquals(HttpStatus.CONFLICT, payAgain.getStatusCode());

        ResponseEntity<String> add = send("ERROR CASE: add a product to a paid order",
                HttpMethod.POST, "/orderitem/save", itemJson(orderId, item.getProduct().getId(), 1));
        assertEquals(HttpStatus.CONFLICT, add.getStatusCode());

        ResponseEntity<String> cancel = send("ERROR CASE: cancel a paid order",
                HttpMethod.PUT, "/order/cancel/" + orderId, null);
        assertEquals(HttpStatus.CONFLICT, cancel.getStatusCode());

        ResponseEntity<String> newOrder = send("The table is free again: open a new order",
                HttpMethod.POST, "/order/save",
                "{\"cafeTable\":{\"id\":" + item.getOrder().getCafeTable().getId() + "}}");
        assertEquals(HttpStatus.CREATED, newOrder.getStatusCode());
    }

    @Test
    void orderWithOnePayment_canOnlyGrow() throws Exception {
        Long sessionId = prepareSession("pay_partial");
        Long orderId = prepareOrder(608, "10.000", 1);
        OrderItem item = firstItem(orderId);
        send("Pay a part: 4.000", HttpMethod.POST, "/payment/card", cardJson("4.000", orderId, sessionId));

        ResponseEntity<String> remove = send("ERROR CASE: remove a product after a payment",
                HttpMethod.DELETE, "/orderitem/delete/" + item.getId(), null);
        assertEquals(HttpStatus.CONFLICT, remove.getStatusCode());

        ResponseEntity<String> quantity = send("ERROR CASE: change a quantity after a payment",
                HttpMethod.PUT, "/orderitem/update/" + item.getId(), itemJson(orderId, item.getProduct().getId(), 5));
        assertEquals(HttpStatus.CONFLICT, quantity.getStatusCode());

        ResponseEntity<String> cancel = send("ERROR CASE: cancel the order after a payment",
                HttpMethod.PUT, "/order/cancel/" + orderId, null);
        assertEquals(HttpStatus.CONFLICT, cancel.getStatusCode());

        ResponseEntity<String> delete = send("ERROR CASE: delete the order after a payment",
                HttpMethod.DELETE, "/order/delete/" + orderId, null);
        assertEquals(HttpStatus.CONFLICT, delete.getStatusCode());

        ResponseEntity<String> add = send("But the client can still order one more: total 20.000",
                HttpMethod.POST, "/orderitem/save", itemJson(orderId, item.getProduct().getId(), 1));
        assertEquals(HttpStatus.CREATED, add.getStatusCode());

        ResponseEntity<String> rest = send("Pay the rest: 16.000",
                HttpMethod.POST, "/payment/card", cardJson("16.000", orderId, sessionId));
        assertEquals(HttpStatus.CREATED, rest.getStatusCode());
        checkStatus(orderId, OrderStatus.PAID);
    }

    @Test
    void wrongRequests_return400or404() throws Exception {
        Long sessionId = prepareSession("pay_wrong");
        Long orderId = prepareOrder(609, "10.000", 1);

        ResponseEntity<String> zero = send("ERROR CASE: pay 0",
                HttpMethod.POST, "/payment/card", cardJson("0", orderId, sessionId));
        assertEquals(HttpStatus.BAD_REQUEST, zero.getStatusCode());

        ResponseEntity<String> noNumber = send("ERROR CASE: card payment without authorization number",
                HttpMethod.POST, "/payment/card",
                "{\"amount\":10.000,\"order\":{\"id\":" + orderId + "},\"cashSession\":{\"id\":" + sessionId + "}}");
        assertEquals(HttpStatus.BAD_REQUEST, noNumber.getStatusCode());

        ResponseEntity<String> unknownOrder = send("ERROR CASE: pay an unknown order",
                HttpMethod.POST, "/payment/card", cardJson("10.000", 9999L, sessionId));
        assertEquals(HttpStatus.NOT_FOUND, unknownOrder.getStatusCode());

        ResponseEntity<String> unknownPayment = send("ERROR CASE: read an unknown payment",
                HttpMethod.GET, "/payment/getone/9999", null);
        assertEquals(HttpStatus.NOT_FOUND, unknownPayment.getStatusCode());
    }

    // ---------- Small tools for the tests ----------

    private void checkStatus(Long orderId, OrderStatus expected) throws Exception {
        ResponseEntity<String> response = send("Check the order (expected: " + expected + ")",
                HttpMethod.GET, "/order/getone/" + orderId, null);
        assertEquals(expected, objectMapper.readValue(response.getBody(), Order.class).getStatus());
    }

    // Creates a user with the 3 roles, logs in, and opens a cash session with 100 dinars
    private Long prepareSession(String username) throws Exception {
        loginAsAdmin();
        signup(username, "\"ROLE_ADMIN\",\"ROLE_CASHIER\",\"ROLE_WAITER\"");
        login(username, "test-password");

        ResponseEntity<String> session = send("Prepare the data: open a cash session with 100 dinars",
                HttpMethod.POST, "/cashsession/open", "{\"openingAmount\":100.000}");
        return objectMapper.readValue(session.getBody(), CashSession.class).getId();
    }

    // Creates a table, a product and an open order: total = price x quantity
    private Long prepareOrder(int tableNumber, String price, int quantity) throws Exception {
        Long tableId = objectMapper.readValue(send("Prepare the data: table number " + tableNumber,
                HttpMethod.POST, "/cafetable/save",
                "{\"number\":" + tableNumber + ",\"seats\":4}").getBody(), CafeTable.class).getId();

        Long categoryId = objectMapper.readValue(send("Prepare the data: a category",
                HttpMethod.POST, "/category/save", "{\"title\":\"Menus\"}").getBody(), Category.class).getId();

        Long productId = objectMapper.readValue(send("Prepare the data: a product at " + price,
                HttpMethod.POST, "/product/save",
                "{\"name\":\"Breakfast\",\"price\":" + price + ",\"category\":{\"id\":" + categoryId + "}}").getBody(),
                Product.class).getId();

        Long orderId = objectMapper.readValue(send("Prepare the data: an open order",
                HttpMethod.POST, "/order/save",
                "{\"cafeTable\":{\"id\":" + tableId + "}}").getBody(), Order.class).getId();

        send("Prepare the data: add the product to the order",
                HttpMethod.POST, "/orderitem/save", itemJson(orderId, productId, quantity));
        return orderId;
    }

    private OrderItem firstItem(Long orderId) throws Exception {
        ResponseEntity<String> response = send("Prepare the data: read the items of the order",
                HttpMethod.GET, "/order/items/" + orderId, null);
        return objectMapper.readValue(response.getBody(), OrderItem[].class)[0];
    }

    private String itemJson(Long orderId, Long productId, int quantity) {
        return "{\"quantity\":" + quantity + ",\"order\":{\"id\":" + orderId + "},\"product\":{\"id\":" + productId + "}}";
    }

    private String cashJson(String amount, String amountGiven, Long orderId, Long sessionId) {
        return "{\"amount\":" + amount + ",\"amountGiven\":" + amountGiven
                + ",\"order\":{\"id\":" + orderId + "},\"cashSession\":{\"id\":" + sessionId + "}}";
    }

    private String cardJson(String amount, Long orderId, Long sessionId) {
        return "{\"amount\":" + amount + ",\"authorizationNumber\":\"AUTH-123\""
                + ",\"order\":{\"id\":" + orderId + "},\"cashSession\":{\"id\":" + sessionId + "}}";
    }
}

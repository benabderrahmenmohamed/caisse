package com.example.caisse;

import com.example.caisse.models.CafeTable;
import com.example.caisse.models.CashSession;
import com.example.caisse.models.Category;
import com.example.caisse.models.Order;
import com.example.caisse.models.Product;
import com.example.caisse.models.User;
import com.example.caisse.repository.UserRepository;
import com.fasterxml.jackson.databind.JsonNode;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.nio.charset.StandardCharsets;
import java.util.Date;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class Step7SecurityTest extends HttpTest {

    @Autowired
    private UserRepository userRepository;

    @Value("${caisse.app.jwtSecret}")
    private String jwtSecret;

    // ---------- Login ----------

    @Test
    void login_returnsAToken() throws Exception {
        prepareUser("sec_login", "ROLE_WAITER");
        token = null;

        ResponseEntity<String> response = signin("Login with the good password", "sec_login", "test-password");

        assertEquals(HttpStatus.OK, response.getStatusCode());
        JsonNode body = objectMapper.readTree(response.getBody());
        assertFalse(body.get("token").asText().isEmpty());
        assertFalse(body.get("refreshToken").asText().isEmpty());
        assertEquals("Bearer", body.get("type").asText());
        assertEquals("ROLE_WAITER", body.get("roles").get(0).asText());
        assertFalse(response.getBody().contains("password"));
    }

    @Test
    void loginWithWrongPasswordOrUnknownUser_returns401() throws Exception {
        prepareUser("sec_wrong", "ROLE_WAITER");
        token = null;

        ResponseEntity<String> password = signin("DENIED: wrong password", "sec_wrong", "bad-password");
        assertEquals(HttpStatus.UNAUTHORIZED, password.getStatusCode());

        ResponseEntity<String> user = signin("DENIED: unknown user", "sec_nobody", "test-password");
        assertEquals(HttpStatus.UNAUTHORIZED, user.getStatusCode());
    }

    @Test
    void loginTwice_works() throws Exception {
        prepareUser("sec_twice", "ROLE_WAITER");
        token = null;

        ResponseEntity<String> first = signin("First login", "sec_twice", "test-password");
        ResponseEntity<String> second = signin("Second login", "sec_twice", "test-password");

        assertEquals(HttpStatus.OK, first.getStatusCode());
        assertEquals(HttpStatus.OK, second.getStatusCode());
        assertNotEquals(objectMapper.readTree(first.getBody()).get("refreshToken"),
                objectMapper.readTree(second.getBody()).get("refreshToken"));
    }

    @Test
    void passwordIsEncryptedInTheDatabase() throws Exception {
        prepareUser("sec_crypt", "ROLE_WAITER");

        User user = userRepository.findByUsername("sec_crypt").orElseThrow();

        System.out.println(">> Password in the database: " + user.getPassword());
        assertTrue(user.getPassword().startsWith("$2a$"));
    }

    // ---------- Tokens ----------

    @Test
    void withoutTokenOrWithWrongToken_returns401() throws Exception {
        String goodToken = token;

        token = null;
        ResponseEntity<String> none = send("DENIED: no token", HttpMethod.GET, "/product/all", null);
        assertEquals(HttpStatus.UNAUTHORIZED, none.getStatusCode());

        token = "this-is-not-a-token";
        ResponseEntity<String> wrong = send("DENIED: this is not a token", HttpMethod.GET, "/product/all", null);
        assertEquals(HttpStatus.UNAUTHORIZED, wrong.getStatusCode());

        token = createToken("another-secret-another-secret-another-secret-another-secret-1234", 60000);
        ResponseEntity<String> fake = send("DENIED: token signed with another secret", HttpMethod.GET, "/product/all", null);
        assertEquals(HttpStatus.UNAUTHORIZED, fake.getStatusCode());

        token = createToken(jwtSecret, -60000);
        ResponseEntity<String> expired = send("DENIED: expired token", HttpMethod.GET, "/product/all", null);
        assertEquals(HttpStatus.UNAUTHORIZED, expired.getStatusCode());

        token = goodToken;
        ResponseEntity<String> good = send("ALLOWED: good token", HttpMethod.GET, "/product/all", null);
        assertEquals(HttpStatus.OK, good.getStatusCode());
    }

    @Test
    void deletedUser_tokenNoLongerWorks() throws Exception {
        prepareUser("sec_deleted", "ROLE_WAITER");
        login("sec_deleted", "test-password");
        String oldToken = token;
        Long id = userRepository.findByUsername("sec_deleted").orElseThrow().getId();

        loginAsAdmin();
        ResponseEntity<String> deleted = send("The admin deletes the user", HttpMethod.DELETE, "/user/delete/" + id, null);
        assertEquals(HttpStatus.NO_CONTENT, deleted.getStatusCode());

        token = oldToken;
        ResponseEntity<String> response = send("DENIED: token of a deleted user", HttpMethod.GET, "/product/all", null);
        assertEquals(HttpStatus.UNAUTHORIZED, response.getStatusCode());
    }

    // ---------- Rights of each role ----------

    @Test
    void onlyTheAdmin_createsUsers() throws Exception {
        prepareUser("sec_waiter1", "ROLE_WAITER");

        token = null;
        ResponseEntity<String> noToken = signup("sec_hacker", "\"ROLE_ADMIN\"");
        assertEquals(HttpStatus.UNAUTHORIZED, noToken.getStatusCode());

        login("sec_waiter1", "test-password");
        ResponseEntity<String> waiter = signup("sec_hacker", "\"ROLE_ADMIN\"");
        assertEquals(HttpStatus.FORBIDDEN, waiter.getStatusCode());

        ResponseEntity<String> list = send("DENIED: a waiter reads the users", HttpMethod.GET, "/user/all", null);
        assertEquals(HttpStatus.FORBIDDEN, list.getStatusCode());
        assertTrue(userRepository.findByUsername("sec_hacker").isEmpty());

        loginAsAdmin();
        ResponseEntity<String> admin = signup("sec_waiter2", "\"ROLE_WAITER\"");
        assertEquals(HttpStatus.CREATED, admin.getStatusCode());
    }

    @Test
    void onlyTheAdmin_changesTheMenu() throws Exception {
        signup("sec_menu", "\"ROLE_WAITER\",\"ROLE_CASHIER\"");
        String category = "{\"title\":\"Security drinks\"}";

        login("sec_menu", "test-password");
        ResponseEntity<String> denied = send("DENIED: a waiter and cashier creates a category",
                HttpMethod.POST, "/category/save", category);
        assertEquals(HttpStatus.FORBIDDEN, denied.getStatusCode());

        ResponseEntity<String> read = send("ALLOWED: but they can read the menu", HttpMethod.GET, "/category/all", null);
        assertEquals(HttpStatus.OK, read.getStatusCode());

        loginAsAdmin();
        ResponseEntity<String> allowed = send("ALLOWED: the admin creates a category",
                HttpMethod.POST, "/category/save", category);
        assertEquals(HttpStatus.CREATED, allowed.getStatusCode());
    }

    @Test
    void onlyTheWaiter_managesOrders_andTheNameComesFromTheToken() throws Exception {
        Long tableId = prepareTable(701);
        prepareUser("sec_waiter3", "ROLE_WAITER");
        prepareUser("sec_cashier3", "ROLE_CASHIER");
        String order = "{\"waiter\":\"somebody_else\",\"cafeTable\":{\"id\":" + tableId + "}}";

        login("sec_cashier3", "test-password");
        ResponseEntity<String> cashier = send("DENIED: a cashier opens an order", HttpMethod.POST, "/order/save", order);
        assertEquals(HttpStatus.FORBIDDEN, cashier.getStatusCode());

        loginAsAdmin();
        ResponseEntity<String> admin = send("DENIED: an admin opens an order", HttpMethod.POST, "/order/save", order);
        assertEquals(HttpStatus.FORBIDDEN, admin.getStatusCode());

        login("sec_waiter3", "test-password");
        ResponseEntity<String> waiter = send("ALLOWED: a waiter opens an order", HttpMethod.POST, "/order/save", order);
        assertEquals(HttpStatus.CREATED, waiter.getStatusCode());
        assertEquals("sec_waiter3", objectMapper.readValue(waiter.getBody(), Order.class).getWaiter());
    }

    @Test
    void waiterAndCashier_takePayments_butNotTheAdmin() throws Exception {
        Long orderId = prepareOrder(702);
        prepareUser("sec_waiter4", "ROLE_WAITER");
        prepareUser("sec_cashier4", "ROLE_CASHIER");

        login("sec_waiter4", "test-password");
        ResponseEntity<String> waiter = send("ALLOWED: the waiter takes 4.000",
                HttpMethod.POST, "/payment/card", cardJson(orderId, openSession()));
        assertEquals(HttpStatus.CREATED, waiter.getStatusCode());

        login("sec_cashier4", "test-password");
        Long cashierSessionId = openSession();
        ResponseEntity<String> cashier = send("ALLOWED: the cashier takes 4.000",
                HttpMethod.POST, "/payment/card", cardJson(orderId, cashierSessionId));
        assertEquals(HttpStatus.CREATED, cashier.getStatusCode());

        loginAsAdmin();
        ResponseEntity<String> admin = send("DENIED: the admin takes a payment",
                HttpMethod.POST, "/payment/card", cardJson(orderId, cashierSessionId));
        assertEquals(HttpStatus.FORBIDDEN, admin.getStatusCode());
    }

    @Test
    void eachUser_usesOnlyTheirOwnCashSession() throws Exception {
        Long orderId = prepareOrder(703);
        prepareUser("sec_amine", "ROLE_CASHIER");
        prepareUser("sec_ghada", "ROLE_CASHIER");
        Long ghadaId = userRepository.findByUsername("sec_ghada").orElseThrow().getId();

        login("sec_amine", "test-password");
        ResponseEntity<String> opened = send("Amine tries to open a session for Ghada: it is opened for Amine",
                HttpMethod.POST, "/cashsession/open", "{\"openingAmount\":100.000,\"user\":{\"id\":" + ghadaId + "}}");
        assertEquals(HttpStatus.CREATED, opened.getStatusCode());
        CashSession amineSession = objectMapper.readValue(opened.getBody(), CashSession.class);
        assertEquals("sec_amine", amineSession.getUser().getUsername());

        login("sec_ghada", "test-password");
        ResponseEntity<String> card = send("DENIED: Ghada takes a card payment in Amine's session",
                HttpMethod.POST, "/payment/card", cardJson(orderId, amineSession.getId()));
        assertEquals(HttpStatus.FORBIDDEN, card.getStatusCode());

        ResponseEntity<String> cash = send("DENIED: Ghada takes a cash payment in Amine's session",
                HttpMethod.POST, "/payment/cash", "{\"amount\":4.000,\"amountGiven\":5.000,\"order\":{\"id\":" + orderId
                        + "},\"cashSession\":{\"id\":" + amineSession.getId() + "}}");
        assertEquals(HttpStatus.FORBIDDEN, cash.getStatusCode());

        ResponseEntity<String> close = send("DENIED: Ghada closes Amine's session",
                HttpMethod.PUT, "/cashsession/close/" + amineSession.getId(), "{\"countedAmount\":0}");
        assertEquals(HttpStatus.FORBIDDEN, close.getStatusCode());

        login("sec_amine", "test-password");
        ResponseEntity<String> own = send("ALLOWED: Amine takes a payment in this session",
                HttpMethod.POST, "/payment/card", cardJson(orderId, amineSession.getId()));
        assertEquals(HttpStatus.CREATED, own.getStatusCode());

        ResponseEntity<String> ownClose = send("ALLOWED: Amine closes this session",
                HttpMethod.PUT, "/cashsession/close/" + amineSession.getId(), "{\"countedAmount\":100.000}");
        assertEquals(HttpStatus.OK, ownClose.getStatusCode());
    }

    // ---------- Small tools for the tests ----------

    private ResponseEntity<String> signin(String action, String username, String password) {
        return send(action, HttpMethod.POST, "/api/auth/signin",
                "{\"username\":\"" + username + "\",\"password\":\"" + password + "\"}");
    }

    // Creates a user with one role
    private void prepareUser(String username, String role) {
        assertEquals(HttpStatus.CREATED, signup(username, "\"" + role + "\"").getStatusCode());
    }

    private String createToken(String secret, long durationMs) {
        return Jwts.builder().subject("tester")
                .expiration(new Date(new Date().getTime() + durationMs))
                .signWith(Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8)), Jwts.SIG.HS512)
                .compact();
    }

    // The session of the user who is logged in
    private Long openSession() throws Exception {
        ResponseEntity<String> response = send("Open a cash session",
                HttpMethod.POST, "/cashsession/open", "{\"openingAmount\":100.000}");
        return objectMapper.readValue(response.getBody(), CashSession.class).getId();
    }

    private Long prepareTable(int number) throws Exception {
        ResponseEntity<String> response = send("Prepare the data: table number " + number,
                HttpMethod.POST, "/cafetable/save", "{\"number\":" + number + ",\"seats\":4}");
        return objectMapper.readValue(response.getBody(), CafeTable.class).getId();
    }

    // An open order with a total of 10.000
    private Long prepareOrder(int tableNumber) throws Exception {
        Long tableId = prepareTable(tableNumber);
        Long categoryId = objectMapper.readValue(send("Prepare the data: a category",
                HttpMethod.POST, "/category/save", "{\"title\":\"Menus\"}").getBody(), Category.class).getId();
        Long productId = objectMapper.readValue(send("Prepare the data: a product",
                HttpMethod.POST, "/product/save", "{\"name\":\"Lunch\",\"price\":10.000,\"category\":{\"id\":" + categoryId + "}}")
                .getBody(), Product.class).getId();
        Long orderId = objectMapper.readValue(send("Prepare the data: an open order",
                HttpMethod.POST, "/order/save", "{\"cafeTable\":{\"id\":" + tableId + "}}").getBody(), Order.class).getId();
        send("Prepare the data: add the product", HttpMethod.POST, "/orderitem/save",
                "{\"quantity\":1,\"order\":{\"id\":" + orderId + "},\"product\":{\"id\":" + productId + "}}");
        return orderId;
    }

    private String cardJson(Long orderId, Long sessionId) {
        return "{\"amount\":4.000,\"authorizationNumber\":\"AUTH-123\",\"order\":{\"id\":" + orderId
                + "},\"cashSession\":{\"id\":" + sessionId + "}}";
    }
}

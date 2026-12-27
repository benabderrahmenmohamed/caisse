package com.example.caisse;

import com.example.caisse.models.CashSession;
import com.example.caisse.models.ERole;
import com.example.caisse.models.User;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class Step5CashSessionTest extends HttpTest {

    // ---------- Users ----------

    @Test
    void createUser_returns201_withoutThePassword() throws Exception {
        ResponseEntity<String> response = send("Create the cashier Amine",
                HttpMethod.POST, "/user/save", userJson("amine", "ROLE_CASHIER"));

        assertEquals(HttpStatus.CREATED, response.getStatusCode());
        User user = toUser(response);
        assertEquals("amine", user.getUsername());
        assertEquals(1, user.getRoles().size());
        assertEquals(ERole.ROLE_CASHIER, user.getRoles().iterator().next().getName());
        assertFalse(response.getBody().contains("password"));
        assertFalse(response.getBody().contains("test-password"));
    }

    @Test
    void createUserWithSameUsernameOrEmail_returns409() throws Exception {
        prepareUser("bilel");

        ResponseEntity<String> username = send("ERROR CASE: the username is already taken",
                HttpMethod.POST, "/user/save",
                "{\"username\":\"bilel\",\"email\":\"other@cafe.test\",\"password\":\"test-password\",\"roles\":[{\"name\":\"ROLE_WAITER\"}]}");
        assertEquals(HttpStatus.CONFLICT, username.getStatusCode());

        ResponseEntity<String> email = send("ERROR CASE: the email is already used",
                HttpMethod.POST, "/user/save",
                "{\"username\":\"bilel2\",\"email\":\"bilel@cafe.test\",\"password\":\"test-password\",\"roles\":[{\"name\":\"ROLE_WAITER\"}]}");
        assertEquals(HttpStatus.CONFLICT, email.getStatusCode());
    }

    @Test
    void createUserWithWrongData_returns400() {
        ResponseEntity<String> email = send("ERROR CASE: wrong email",
                HttpMethod.POST, "/user/save",
                "{\"username\":\"chiraz\",\"email\":\"not-an-email\",\"password\":\"test-password\",\"roles\":[{\"name\":\"ROLE_WAITER\"}]}");
        assertEquals(HttpStatus.BAD_REQUEST, email.getStatusCode());

        ResponseEntity<String> noRole = send("ERROR CASE: a user without role",
                HttpMethod.POST, "/user/save",
                "{\"username\":\"chiraz\",\"email\":\"chiraz@cafe.test\",\"password\":\"test-password\"}");
        assertEquals(HttpStatus.BAD_REQUEST, noRole.getStatusCode());

        ResponseEntity<String> unknownRole = send("ERROR CASE: a role that does not exist",
                HttpMethod.POST, "/user/save", userJson("chiraz", "ROLE_KING"));
        assertEquals(HttpStatus.BAD_REQUEST, unknownRole.getStatusCode());
    }

    @Test
    void updateUser_returns200() throws Exception {
        Long id = prepareUser("dorra");

        ResponseEntity<String> response = send("Dorra becomes waiter AND cashier",
                HttpMethod.PUT, "/user/update/" + id,
                "{\"username\":\"dorra\",\"email\":\"dorra@cafe.test\",\"password\":\"test-password\","
                        + "\"roles\":[{\"name\":\"ROLE_WAITER\"},{\"name\":\"ROLE_CASHIER\"}]}");
        assertEquals(HttpStatus.OK, response.getStatusCode());

        ResponseEntity<String> saved = send("Read the user again",
                HttpMethod.GET, "/user/getone/" + id, null);
        assertEquals(2, toUser(saved).getRoles().size());
    }

    @Test
    void deleteUser() throws Exception {
        Long id = prepareUser("emna");
        ResponseEntity<String> deleted = send("Delete a user without cash session",
                HttpMethod.DELETE, "/user/delete/" + id, null);
        assertEquals(HttpStatus.NO_CONTENT, deleted.getStatusCode());

        ResponseEntity<String> read = send("The user must not exist any more",
                HttpMethod.GET, "/user/getone/" + id, null);
        assertEquals(HttpStatus.NOT_FOUND, read.getStatusCode());

        Long cashierId = prepareUser("farouk");
        login("farouk", "test-password");
        prepareSession();
        loginAsAdmin();
        ResponseEntity<String> refused = send("ERROR CASE: delete a user who has a cash session",
                HttpMethod.DELETE, "/user/delete/" + cashierId, null);
        assertEquals(HttpStatus.CONFLICT, refused.getStatusCode());
    }

    // ---------- Cash sessions ----------

    @Test
    void openAndCloseTheSession() throws Exception {
        prepareUser("ghada");
        login("ghada", "test-password");

        ResponseEntity<String> opened = send("Ghada opens the session with 100 dinars in the drawer",
                HttpMethod.POST, "/cashsession/open", sessionJson("100"));
        assertEquals(HttpStatus.CREATED, opened.getStatusCode());
        CashSession session = toSession(opened);
        assertNotNull(session.getOpenedAt());
        assertNull(session.getClosedAt());
        assertEquals(new BigDecimal("100.000"), session.getOpeningAmount());
        assertEquals("ghada", session.getUser().getUsername());

        ResponseEntity<String> closed = send("Ghada counts the money and closes the session",
                HttpMethod.PUT, "/cashsession/close/" + session.getId(), "{\"countedAmount\":100.000}");
        assertEquals(HttpStatus.OK, closed.getStatusCode());

        ResponseEntity<String> saved = send("Read the session again",
                HttpMethod.GET, "/cashsession/getone/" + session.getId(), null);
        assertNotNull(toSession(saved).getClosedAt());
        assertEquals(new BigDecimal("100.000"), toSession(saved).getCountedAmount());
    }

    @Test
    void secondOpenSession_returns409() throws Exception {
        prepareUser("hedi");
        prepareUser("ines");
        login("hedi", "test-password");
        Long sessionId = prepareSession();

        ResponseEntity<String> second = send("ERROR CASE: Hedi opens a second session",
                HttpMethod.POST, "/cashsession/open", sessionJson("50.000"));
        assertEquals(HttpStatus.CONFLICT, second.getStatusCode());

        login("ines", "test-password");
        ResponseEntity<String> other = send("Another user can open a session at the same time",
                HttpMethod.POST, "/cashsession/open", sessionJson("50.000"));
        assertEquals(HttpStatus.CREATED, other.getStatusCode());

        login("hedi", "test-password");
        send("Hedi closes the first session",
                HttpMethod.PUT, "/cashsession/close/" + sessionId, "{\"countedAmount\":100.000}");
        ResponseEntity<String> next = send("Now Hedi can open a new one",
                HttpMethod.POST, "/cashsession/open", sessionJson("50.000"));
        assertEquals(HttpStatus.CREATED, next.getStatusCode());
    }

    @Test
    void closeTwice_returns409() throws Exception {
        prepareUser("jalel");
        login("jalel", "test-password");
        Long sessionId = prepareSession();
        send("Close the session",
                HttpMethod.PUT, "/cashsession/close/" + sessionId, "{\"countedAmount\":100.000}");

        ResponseEntity<String> response = send("ERROR CASE: close it again with another amount",
                HttpMethod.PUT, "/cashsession/close/" + sessionId, "{\"countedAmount\":1.000}");
        assertEquals(HttpStatus.CONFLICT, response.getStatusCode());

        ResponseEntity<String> saved = send("The first counted amount must not change",
                HttpMethod.GET, "/cashsession/getone/" + sessionId, null);
        assertEquals(new BigDecimal("100.000"), toSession(saved).getCountedAmount());
    }

    @Test
    void wrongRequests_return400or404() throws Exception {
        prepareUser("khalil");
        login("khalil", "test-password");

        ResponseEntity<String> negative = send("ERROR CASE: open with a negative amount",
                HttpMethod.POST, "/cashsession/open", sessionJson("-5.000"));
        assertEquals(HttpStatus.BAD_REQUEST, negative.getStatusCode());

        ResponseEntity<String> unknownSession = send("ERROR CASE: close an unknown session",
                HttpMethod.PUT, "/cashsession/close/9999", "{\"countedAmount\":100.000}");
        assertEquals(HttpStatus.NOT_FOUND, unknownSession.getStatusCode());

        Long sessionId = prepareSession();
        ResponseEntity<String> noAmount = send("ERROR CASE: close without counting the money",
                HttpMethod.PUT, "/cashsession/close/" + sessionId, "{}");
        assertEquals(HttpStatus.BAD_REQUEST, noAmount.getStatusCode());

        ResponseEntity<String> saved = send("The session must still be open",
                HttpMethod.GET, "/cashsession/getone/" + sessionId, null);
        assertNull(toSession(saved).getClosedAt());
    }

    @Test
    void closingDataInTheOpenRequest_isIgnored() throws Exception {
        prepareUser("lina");
        login("lina", "test-password");

        ResponseEntity<String> response = send("Try to open a session that is already closed",
                HttpMethod.POST, "/cashsession/open",
                "{\"openingAmount\":100.000,\"countedAmount\":999.000,\"closedAt\":\"2020-01-01T00:00:00\"}");

        assertEquals(HttpStatus.CREATED, response.getStatusCode());
        assertNull(toSession(response).getClosedAt());
        assertNull(toSession(response).getCountedAmount());
        assertTrue(toSession(response).getOpenedAt().getYear() > 2020);
    }

    // ---------- Small tools for the tests ----------

    private Long prepareUser(String username) throws Exception {
        return toUser(send("Prepare the data: user " + username,
                HttpMethod.POST, "/user/save", userJson(username, "ROLE_CASHIER"))).getId();
    }

    // The session of the user who is logged in
    private Long prepareSession() throws Exception {
        return toSession(send("Prepare the data: an open cash session",
                HttpMethod.POST, "/cashsession/open", sessionJson("100.000"))).getId();
    }

    private String userJson(String username, String role) {
        return "{\"username\":\"" + username + "\",\"email\":\"" + username + "@cafe.test\","
                + "\"password\":\"test-password\",\"roles\":[{\"name\":\"" + role + "\"}]}";
    }

    private String sessionJson(String openingAmount) {
        return "{\"openingAmount\":" + openingAmount + "}";
    }

    private User toUser(ResponseEntity<String> response) throws Exception {
        return objectMapper.readValue(response.getBody(), User.class);
    }

    private CashSession toSession(ResponseEntity<String> response) throws Exception {
        return objectMapper.readValue(response.getBody(), CashSession.class);
    }
}

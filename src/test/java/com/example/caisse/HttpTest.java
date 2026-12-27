package com.example.caisse;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

// Parent of all the test classes: starts the app, logs in and sends the requests
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
abstract class HttpTest {

    // The token of "tester", a user with the 3 roles. The tests of steps 1 to 6 use it:
    // they check the business rules. The rights of each role are checked in step 7.
    private static String testerToken;

    @Autowired
    protected TestRestTemplate restTemplate;

    @Autowired
    protected ObjectMapper objectMapper;

    @Value("${caisse.app.adminUsername}")
    private String adminUsername;

    @Value("${caisse.app.adminPassword}")
    private String adminPassword;

    // The token sent with each request (null = no token)
    protected String token;

    @BeforeEach
    void loginAsTester() throws Exception {
        if (testerToken == null) {
            loginAsAdmin();
            signup("tester", "\"ROLE_ADMIN\",\"ROLE_CASHIER\",\"ROLE_WAITER\"");
            login("tester", "test-password");
            testerToken = token;
        }
        token = testerToken;
    }

    protected void loginAsAdmin() throws Exception {
        login(adminUsername, adminPassword);
    }

    // After this method, all the requests are sent with the token of this user
    protected void login(String username, String password) throws Exception {
        token = null;
        ResponseEntity<String> response = send("Login: " + username, HttpMethod.POST, "/api/auth/signin",
                "{\"username\":\"" + username + "\",\"password\":\"" + password + "\"}");
        token = objectMapper.readTree(response.getBody()).get("token").asText();
    }

    // roles: "ROLE_WAITER" with its quotes, several roles are separated by a comma
    protected ResponseEntity<String> signup(String username, String roles) {
        return send("Create the user " + username, HttpMethod.POST, "/api/auth/signup",
                "{\"username\":\"" + username + "\",\"email\":\"" + username + "@cafe.test\","
                        + "\"password\":\"test-password\",\"role\":[" + roles + "]}");
    }

    // Sends a real HTTP request and prints everything in the console
    protected ResponseEntity<String> send(String action, HttpMethod method, String url, String json) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        if (token != null) {
            headers.setBearerAuth(token);
        }
        ResponseEntity<String> response =
                restTemplate.exchange(url, method, new HttpEntity<>(json, headers), String.class);

        System.out.println();
        System.out.println(">> " + action);
        System.out.println("   Request : " + method + " " + url + (token == null ? " (no token)" : " (with a token)"));
        if (json != null) {
            System.out.println("   Sent    : " + json);
        }
        System.out.println("   Code    : " + response.getStatusCode());
        System.out.println("   Received: " + (response.getBody() == null ? "(empty)" : response.getBody()));
        return response;
    }
}

package com.example.caisse;

import com.example.caisse.models.Category;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class Step1CategoryTest extends HttpTest {

    @Test
    void createCategory_returns201() throws Exception {
        ResponseEntity<String> response = send("Create the category Hot drinks",
                HttpMethod.POST, "/category/save",
                "{\"title\":\"Hot drinks\",\"description\":\"Coffee and tea\"}");

        assertEquals(HttpStatus.CREATED, response.getStatusCode());
        Category category = toCategory(response);
        assertNotNull(category.getId());
        assertEquals("Hot drinks", category.getTitle());
        assertEquals("Coffee and tea", category.getDescription());
    }

    @Test
    void createCategoryWithoutTitle_returns400() {
        ResponseEntity<String> response = send("ERROR CASE: create a category with an empty title",
                HttpMethod.POST, "/category/save",
                "{\"title\":\"\",\"description\":\"No title\"}");

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
    }

    @Test
    void createCategoryWithExistingId_doesNotReplaceTheOldOne() throws Exception {
        Long id = prepareCategory("Juices");

        ResponseEntity<String> response = send("Try to choose the id: the database must give a new one",
                HttpMethod.POST, "/category/save",
                "{\"id\":" + id + ",\"title\":\"Hacked\"}");

        assertEquals(HttpStatus.CREATED, response.getStatusCode());
        assertNotEquals(id, toCategory(response).getId());

        ResponseEntity<String> old = send("Check that the old category did not change",
                HttpMethod.GET, "/category/getone/" + id, null);
        assertEquals("Juices", toCategory(old).getTitle());
    }

    @Test
    void getAllCategories_returns200() throws Exception {
        prepareCategory("Cakes");
        prepareCategory("Sandwiches");

        ResponseEntity<String> response = send("List all the categories",
                HttpMethod.GET, "/category/all", null);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertTrue(response.getBody().contains("Cakes"));
        assertTrue(response.getBody().contains("Sandwiches"));
    }

    @Test
    void getCategoryById_returns200() throws Exception {
        Long id = prepareCategory("Ice creams");

        ResponseEntity<String> response = send("Read one category",
                HttpMethod.GET, "/category/getone/" + id, null);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals("Ice creams", toCategory(response).getTitle());
    }

    @Test
    void getUnknownCategory_returns404() {
        ResponseEntity<String> response = send("ERROR CASE: read a category that does not exist",
                HttpMethod.GET, "/category/getone/9999", null);

        assertEquals(HttpStatus.NOT_FOUND, response.getStatusCode());
        assertTrue(response.getBody().contains("Category not found: 9999"));
    }

    @Test
    void updateCategory_returns200() throws Exception {
        Long id = prepareCategory("Cold drink");

        ResponseEntity<String> response = send("Correct the title of the category",
                HttpMethod.PUT, "/category/update/" + id,
                "{\"title\":\"Cold drinks\",\"description\":\"Water and soda\"}");
        assertEquals(HttpStatus.OK, response.getStatusCode());

        ResponseEntity<String> saved = send("Read it again, to check that the database changed",
                HttpMethod.GET, "/category/getone/" + id, null);
        assertEquals("Cold drinks", toCategory(saved).getTitle());
        assertEquals("Water and soda", toCategory(saved).getDescription());
    }

    @Test
    void updateUnknownCategory_returns404() {
        ResponseEntity<String> response = send("ERROR CASE: update a category that does not exist",
                HttpMethod.PUT, "/category/update/9999", "{\"title\":\"Nothing\"}");

        assertEquals(HttpStatus.NOT_FOUND, response.getStatusCode());
    }

    @Test
    void deleteCategory_returns204() throws Exception {
        Long id = prepareCategory("Old category");

        ResponseEntity<String> response = send("Delete the category",
                HttpMethod.DELETE, "/category/delete/" + id, null);
        assertEquals(HttpStatus.NO_CONTENT, response.getStatusCode());

        ResponseEntity<String> deleted = send("Read it again: it must not exist any more",
                HttpMethod.GET, "/category/getone/" + id, null);
        assertEquals(HttpStatus.NOT_FOUND, deleted.getStatusCode());
    }

    @Test
    void deleteUnknownCategory_returns404() {
        ResponseEntity<String> response = send("ERROR CASE: delete a category that does not exist",
                HttpMethod.DELETE, "/category/delete/9999", null);

        assertEquals(HttpStatus.NOT_FOUND, response.getStatusCode());
    }

    // ---------- Small tools for the tests ----------

    // Creates a category for a test and returns its id
    private Long prepareCategory(String title) throws Exception {
        ResponseEntity<String> response = send("Prepare the data: category " + title,
                HttpMethod.POST, "/category/save", "{\"title\":\"" + title + "\"}");
        return toCategory(response).getId();
    }

    // Changes the JSON received into a Category object
    private Category toCategory(ResponseEntity<String> response) throws Exception {
        return objectMapper.readValue(response.getBody(), Category.class);
    }
}

package com.example.caisse;

import com.example.caisse.models.CafeTable;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class Step3CafeTableTest extends HttpTest {

    @Test
    void createTable_returns201() throws Exception {
        ResponseEntity<String> response = send("Create table number 1 with 4 seats",
                HttpMethod.POST, "/cafetable/save", "{\"number\":1,\"seats\":4}");

        assertEquals(HttpStatus.CREATED, response.getStatusCode());
        CafeTable table = toTable(response);
        assertNotNull(table.getId());
        assertEquals(1, table.getNumber());
        assertEquals(4, table.getSeats());
    }

    @Test
    void createTableWithWrongData_returns400() {
        ResponseEntity<String> noNumber = send("ERROR CASE: a table without number",
                HttpMethod.POST, "/cafetable/save", "{\"seats\":4}");
        assertEquals(HttpStatus.BAD_REQUEST, noNumber.getStatusCode());

        ResponseEntity<String> noSeat = send("ERROR CASE: a table with 0 seats",
                HttpMethod.POST, "/cafetable/save", "{\"number\":2,\"seats\":0}");
        assertEquals(HttpStatus.BAD_REQUEST, noSeat.getStatusCode());
    }

    @Test
    void getAllTables_returns200() throws Exception {
        prepareTable(31, 2);
        prepareTable(32, 6);

        ResponseEntity<String> response = send("List all the tables",
                HttpMethod.GET, "/cafetable/all", null);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertTrue(response.getBody().contains("\"number\":31"));
        assertTrue(response.getBody().contains("\"number\":32"));
    }

    @Test
    void getTableById_returns200() throws Exception {
        Long id = prepareTable(40, 2);

        ResponseEntity<String> response = send("Read one table",
                HttpMethod.GET, "/cafetable/getone/" + id, null);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(40, toTable(response).getNumber());
    }

    @Test
    void updateTable_returns200() throws Exception {
        Long id = prepareTable(50, 2);

        ResponseEntity<String> response = send("Add 2 seats to the table",
                HttpMethod.PUT, "/cafetable/update/" + id, "{\"number\":50,\"seats\":4}");
        assertEquals(HttpStatus.OK, response.getStatusCode());

        ResponseEntity<String> saved = send("Read it again, to check that the database changed",
                HttpMethod.GET, "/cafetable/getone/" + id, null);
        assertEquals(4, toTable(saved).getSeats());
    }

    @Test
    void deleteTable_returns204() throws Exception {
        Long id = prepareTable(60, 2);

        ResponseEntity<String> response = send("Delete the table",
                HttpMethod.DELETE, "/cafetable/delete/" + id, null);
        assertEquals(HttpStatus.NO_CONTENT, response.getStatusCode());

        ResponseEntity<String> deleted = send("Read it again: it must not exist any more",
                HttpMethod.GET, "/cafetable/getone/" + id, null);
        assertEquals(HttpStatus.NOT_FOUND, deleted.getStatusCode());
    }

    @Test
    void unknownTable_returns404() {
        ResponseEntity<String> read = send("ERROR CASE: read a table that does not exist",
                HttpMethod.GET, "/cafetable/getone/9999", null);
        assertEquals(HttpStatus.NOT_FOUND, read.getStatusCode());
        assertTrue(read.getBody().contains("Table not found: 9999"));

        ResponseEntity<String> update = send("ERROR CASE: update a table that does not exist",
                HttpMethod.PUT, "/cafetable/update/9999", "{\"number\":1,\"seats\":4}");
        assertEquals(HttpStatus.NOT_FOUND, update.getStatusCode());

        ResponseEntity<String> delete = send("ERROR CASE: delete a table that does not exist",
                HttpMethod.DELETE, "/cafetable/delete/9999", null);
        assertEquals(HttpStatus.NOT_FOUND, delete.getStatusCode());
    }

    @Test
    void createTableWithExistingNumber_returns409() throws Exception {
        prepareTable(70, 2);

        ResponseEntity<String> response = send("ERROR CASE: create a second table number 70",
                HttpMethod.POST, "/cafetable/save", "{\"number\":70,\"seats\":6}");

        assertEquals(HttpStatus.CONFLICT, response.getStatusCode());
        assertTrue(response.getBody().contains("This table number already exists: 70"));
    }

    @Test
    void updateTableWithExistingNumber_returns409() throws Exception {
        prepareTable(80, 2);
        Long id = prepareTable(81, 2);

        ResponseEntity<String> response = send("ERROR CASE: change number 81 to 80, already used",
                HttpMethod.PUT, "/cafetable/update/" + id, "{\"number\":80,\"seats\":2}");
        assertEquals(HttpStatus.CONFLICT, response.getStatusCode());

        ResponseEntity<String> saved = send("The table must keep its number 81",
                HttpMethod.GET, "/cafetable/getone/" + id, null);
        assertEquals(81, toTable(saved).getNumber());
    }

    // ---------- Small tools for the tests ----------

    private Long prepareTable(int number, int seats) throws Exception {
        ResponseEntity<String> response = send("Prepare the data: table number " + number,
                HttpMethod.POST, "/cafetable/save", "{\"number\":" + number + ",\"seats\":" + seats + "}");
        return toTable(response).getId();
    }

    private CafeTable toTable(ResponseEntity<String> response) throws Exception {
        return objectMapper.readValue(response.getBody(), CafeTable.class);
    }
}

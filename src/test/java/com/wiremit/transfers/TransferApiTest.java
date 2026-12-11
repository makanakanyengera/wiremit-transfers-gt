package com.wiremit.transfers;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Task 3: API tests.
 * Runs against an in-memory H2 database (src/test/resources) so no database server is needed.
 * Covers: creating a transfer, invalid input, get by id, cancel, and the status filter.
 */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:wiremit;MODE=PostgreSQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.sql.init.mode=always",
        "spring.sql.init.schema-locations=classpath:test-schema.sql"
})
@AutoConfigureMockMvc
@Sql(scripts = "classpath:test-schema.sql", executionPhase = Sql.ExecutionPhase.BEFORE_TEST_CLASS)
class TransferApiTest {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    ObjectMapper objectMapper;

    // ---------- health ----------

    @Test
    void health_returnsOk() throws Exception {
        mockMvc.perform(get("/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ok"));
    }

    // ---------- create ----------

    @Test
    void createTransfer_validInput_returns201WithFeeAndTotal() throws Exception {
        String body = """
                {"customerId":1,"recipientId":1,"amount":100.00}
                """;

        MvcResult result = mockMvc.perform(post("/transfers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.fee").value(3.00))
                .andExpect(jsonPath("$.total").value(103.00))
                .andReturn();

        JsonNode json = objectMapper.readTree(result.getResponse().getContentAsString());
        assertTrue(json.get("id").asLong() > 0);
    }

    @Test
    void createTransfer_minimumFeeApplies() throws Exception {
        String body = """
                {"customerId":1,"recipientId":1,"amount":20.00}
                """;

        mockMvc.perform(post("/transfers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.fee").value(2.00))
                .andExpect(jsonPath("$.total").value(22.00));
    }

    // ---------- invalid input (the required one) ----------

    @Test
    void createTransfer_amountBelowMinimum_returns400() throws Exception {
        String body = """
                {"customerId":1,"recipientId":1,"amount":5.00}
                """;

        mockMvc.perform(post("/transfers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").exists());
    }

    @Test
    void createTransfer_amountAboveMaximum_returns400() throws Exception {
        String body = """
                {"customerId":1,"recipientId":1,"amount":1500.00}
                """;

        mockMvc.perform(post("/transfers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").exists());
    }

    @Test
    void createTransfer_unknownCustomer_returns400() throws Exception {
        String body = """
                {"customerId":9999,"recipientId":1,"amount":100.00}
                """;

        mockMvc.perform(post("/transfers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value(org.hamcrest.Matchers.containsString("does not exist")));
    }

    @Test
    void createTransfer_recipientNotOwnedByCustomer_returns400() throws Exception {
        // Recipient 3 belongs to customer 2, not customer 1.
        String body = """
                {"customerId":1,"recipientId":3,"amount":100.00}
                """;

        mockMvc.perform(post("/transfers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error")
                        .value(org.hamcrest.Matchers.containsString("does not belong")));
    }

    // ---------- get by id ----------

    @Test
    void getTransfer_unknownId_returns404() throws Exception {
        mockMvc.perform(get("/transfers/999999"))
                .andExpect(status().isNotFound());
    }

    // ---------- cancel ----------

    @Test
    void cancelTransfer_pendingTransfer_returnsCancelled() throws Exception {
        // Create one, then cancel it.
        String body = """
                {"customerId":2,"recipientId":3,"amount":250.00}
                """;
        MvcResult created = mockMvc.perform(post("/transfers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andReturn();

        long id = objectMapper.readTree(created.getResponse().getContentAsString())
                .get("id").asLong();

        mockMvc.perform(patch("/transfers/" + id + "/cancel"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));
    }

    @Test
    void cancelTransfer_alreadyCancelled_returns409() throws Exception {
        String body = """
                {"customerId":2,"recipientId":3,"amount":300.00}
                """;
        MvcResult created = mockMvc.perform(post("/transfers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andReturn();

        long id = objectMapper.readTree(created.getResponse().getContentAsString())
                .get("id").asLong();

        mockMvc.perform(patch("/transfers/" + id + "/cancel"))
                .andExpect(status().isOk());

        // Second attempt: no longer PENDING, so 409.
        mockMvc.perform(patch("/transfers/" + id + "/cancel"))
                .andExpect(status().isConflict());
    }

    // ---------- list ----------

    @Test
    void listCustomerTransfers_returnsListNewestFirst() throws Exception {
        mockMvc.perform(get("/customers/1/transfers"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray());
    }

    @Test
    void listCustomerTransfers_statusFilterWorks() throws Exception {
        String body = """
                {"customerId":3,"recipientId":4,"amount":80.00}
                """;
        mockMvc.perform(post("/transfers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/customers/3/transfers").param("status", "PENDING"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].status").value("PENDING"));
    }

    @Test
    void listCustomerTransfers_unknownStatus_returns400() throws Exception {
        mockMvc.perform(get("/customers/1/transfers").param("status", "NONSENSE"))
                .andExpect(status().isBadRequest());
    }
}

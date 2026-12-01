package com.collega.paymentgateway.simulator;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(CoreBankController.class)
@AutoConfigureMockMvc(addFilters = false)
@ActiveProfiles("local")
class CoreBankControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void debitsSuccessfullyAndReturnsReference() throws Exception {
        mockMvc.perform(post("/api/corebank/debit")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"account\":\"1234567890\",\"amount\":250000}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUCCESS"))
                .andExpect(jsonPath("$.corebankReference").isNotEmpty());
    }

    @Test
    void rejectsDebitWhenAccountHasNoBalance() throws Exception {
        mockMvc.perform(post("/api/corebank/debit")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"account\":\"0001234567\",\"amount\":250000}"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.status").value("INSUFFICIENT_BALANCE"));
    }

    @Test
    void rejectsDebitAboveLimit() throws Exception {
        mockMvc.perform(post("/api/corebank/debit")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"account\":\"1234567890\",\"amount\":10000001}"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.status").value("INSUFFICIENT_BALANCE"));
    }
}

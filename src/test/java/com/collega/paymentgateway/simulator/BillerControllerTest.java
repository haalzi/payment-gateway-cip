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

@WebMvcTest(BillerController.class)
@AutoConfigureMockMvc(addFilters = false)
@ActiveProfiles("local")
class BillerControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void paysSuccessfullyAndReturnsReference() throws Exception {
        mockMvc.perform(post("/api/biller/pay")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"orderId\":\"INV-12345\",\"amount\":250000,\"paymentMethod\":\"VIRTUAL_ACCOUNT\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUCCESS"))
                .andExpect(jsonPath("$.billerReference").isNotEmpty());
    }

    @Test
    void failsWhenOrderIdSignalsFailure() throws Exception {
        mockMvc.perform(post("/api/biller/pay")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"orderId\":\"INV-FAIL-1\",\"amount\":250000,\"paymentMethod\":\"VA\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value("BILLER_FAILED"));
    }
}

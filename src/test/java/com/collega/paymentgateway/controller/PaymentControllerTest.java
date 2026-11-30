package com.collega.paymentgateway.controller;

import com.collega.paymentgateway.entity.TransactionStatus;
import com.collega.paymentgateway.dto.CreatePaymentRequest;
import com.collega.paymentgateway.dto.PaymentResponse;
import com.collega.paymentgateway.service.PaymentService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(PaymentController.class)
@AutoConfigureMockMvc(addFilters = false)
class PaymentControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private PaymentService paymentService;

    @Test
    void createsPaymentAndReturnsSuccessBody() throws Exception {
        when(paymentService.createPayment(any(CreatePaymentRequest.class), eq(null)))
                .thenReturn(new PaymentResponse("tx-1", "INV-1", TransactionStatus.SUCCESS, "CB1", "BILL1", null));

        mockMvc.perform(post("/api/payments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"orderId":"INV-1","channel":"MOBILE_BANKING","amount":250000,
                                 "currency":"IDR","paymentMethod":"VIRTUAL_ACCOUNT","account":"1234567890"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.transactionId").value("tx-1"))
                .andExpect(jsonPath("$.status").value("SUCCESS"))
                .andExpect(jsonPath("$.corebankReference").value("CB1"))
                .andExpect(jsonPath("$.billerReference").value("BILL1"))
                .andExpect(jsonPath("$.message").doesNotExist());
    }

    @Test
    void returnsFailedBodyWithoutReferences() throws Exception {
        when(paymentService.createPayment(any(CreatePaymentRequest.class), eq(null)))
                .thenReturn(new PaymentResponse("tx-2", "INV-2", TransactionStatus.FAILED, null, null, "Insufficient balance"));

        mockMvc.perform(post("/api/payments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"orderId":"INV-2","channel":"ATM","amount":250000,
                                 "currency":"IDR","paymentMethod":"VA"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("FAILED"))
                .andExpect(jsonPath("$.message").value("Insufficient balance"))
                .andExpect(jsonPath("$.corebankReference").doesNotExist());
    }

    @Test
    void rejectsRequestWithoutRequiredFields() throws Exception {
        mockMvc.perform(post("/api/payments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"orderId\":\"\",\"amount\":0}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void rejectsUnknownChannelValue() throws Exception {
        mockMvc.perform(post("/api/payments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"orderId":"INV-3","channel":"TELLER","amount":250000,
                                 "currency":"IDR","paymentMethod":"VA"}
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void returnsPaymentById() throws Exception {
        UUID id = UUID.fromString("11111111-2222-3333-4444-555555555555");
        when(paymentService.getPayment(id))
                .thenReturn(new PaymentResponse(id.toString(), "INV-4", TransactionStatus.SUCCESS, "CB1", "BILL1", null));

        mockMvc.perform(get("/api/payments/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.transactionId").value(id.toString()))
                .andExpect(jsonPath("$.orderId").value("INV-4"));
    }
}

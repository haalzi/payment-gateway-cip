package com.collega.paymentgateway.exception;

import com.collega.paymentgateway.entity.TransactionStatus;
import com.collega.paymentgateway.controller.PaymentController;
import com.collega.paymentgateway.dto.CreatePaymentRequest;
import com.collega.paymentgateway.dto.PaymentResponse;
import com.collega.paymentgateway.service.PaymentService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(PaymentController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import(GlobalExceptionHandler.class)
class GlobalExceptionHandlerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private PaymentService paymentService;

    @Test
    void returnsStructuredNotFoundError() throws Exception {
        UUID id = UUID.fromString("11111111-2222-3333-4444-555555555555");
        when(paymentService.getPayment(id)).thenThrow(new PaymentNotFoundException(id));

        mockMvc.perform(get("/api/payments/{id}", id))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("PAYMENT_NOT_FOUND"))
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.path").value("/api/payments/" + id))
                .andExpect(jsonPath("$.timestamp").exists());
    }

    @Test
    void returnsValidationErrorWithFieldDetails() throws Exception {
        mockMvc.perform(post("/api/payments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"orderId\":\"\",\"amount\":0}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("orderId")))
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("amount")));
    }

    @Test
    void returnsConflictForDuplicateOrderId() throws Exception {
        when(paymentService.createPayment(any(CreatePaymentRequest.class), any()))
                .thenThrow(new BusinessException(ErrorCode.DUPLICATE_ORDER_ID, "Order id already used: INV-1"));

        mockMvc.perform(post("/api/payments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"orderId":"INV-1","channel":"ATM","amount":1000,
                                 "currency":"IDR","paymentMethod":"VA","account":"1234567890"}
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("DUPLICATE_ORDER_ID"));
    }

    @Test
    void returnsBadGatewayForIntegrationFailure() throws Exception {
        when(paymentService.createPayment(any(CreatePaymentRequest.class), any()))
                .thenThrow(new IntegrationException(ErrorCode.BILLER_UNAVAILABLE, "down"));

        mockMvc.perform(post("/api/payments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"orderId":"INV-2","channel":"ATM","amount":1000,
                                 "currency":"IDR","paymentMethod":"VA","account":"1234567890"}
                                """))
                .andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.code").value("BILLER_UNAVAILABLE"))
                .andExpect(jsonPath("$.message").value("Downstream service failure"));
    }

    @Test
    void returnsBadRequestForMalformedJson() throws Exception {
        mockMvc.perform(post("/api/payments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{invalid json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.message").value("Malformed request body"));
    }

    @Test
    void returnsBadRequestForInvalidChannelValue() throws Exception {
        mockMvc.perform(post("/api/payments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"orderId":"INV-3","channel":"TELLER","amount":1000,
                                 "currency":"IDR","paymentMethod":"VA"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("channel")))
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("TELLER")));
    }

    @Test
    void namesFieldWhenValueHasWrongType() throws Exception {
        mockMvc.perform(post("/api/payments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"orderId":"INV-5","channel":"ATM","amount":"banyak","paymentMethod":"VA"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("amount")))
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("banyak")));
    }

    @Test
    void returnsBodyForSuccessfulPayment() throws Exception {
        when(paymentService.createPayment(any(CreatePaymentRequest.class), any()))
                .thenReturn(new PaymentResponse("tx-1", "INV-9", TransactionStatus.SUCCESS, "CB1", "BILL1", null));

        mockMvc.perform(post("/api/payments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"orderId":"INV-9","channel":"ATM","amount":1000,
                                 "currency":"IDR","paymentMethod":"VA","account":"1234567890"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUCCESS"));
    }
}

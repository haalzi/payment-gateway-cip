package com.collega.paymentgateway.config;

import com.collega.paymentgateway.repository.TransactionRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.DEFINED_PORT)
@ActiveProfiles("local")
@TestPropertySource(properties = {
        "server.port=18092",
        "app.corebank.url=http://localhost:18092",
        "app.biller.url=http://localhost:18092",
        "app.security.jwt.private-key-location=classpath:keys/test-jwt-private.pem",
        "app.security.jwt.public-key-location=classpath:keys/test-jwt-public.pem"
})
class SecurityIntegrationTest {

    private static final String BASE_URL = "http://localhost:18092";

    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Autowired
    private TransactionRepository transactionRepository;

    @AfterEach
    void cleanUp() {
        transactionRepository.deleteAll();
    }

    private String paymentBody(String orderId) {
        return """
                {"orderId":"%s","channel":"MOBILE_BANKING","amount":250000,
                 "currency":"IDR","paymentMethod":"VIRTUAL_ACCOUNT","account":"1234567890"}
                """.formatted(orderId);
    }

    private HttpResponse<String> post(String path, String body, String token) throws Exception {
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(BASE_URL + path))
                .timeout(Duration.ofSeconds(20))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body));
        if (token != null) {
            builder.header("Authorization", "Bearer " + token);
        }
        return httpClient.send(builder.build(), HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> get(String path) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create(BASE_URL + path))
                .timeout(Duration.ofSeconds(20))
                .GET()
                .build();
        return httpClient.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private String obtainToken() throws Exception {
        HttpResponse<String> response = post("/api/auth/token",
                "{\"username\":\"demo\",\"account\":\"1234567890\"}", null);

        assertThat(response.statusCode()).isEqualTo(200);
        JsonNode body = objectMapper.readTree(response.body());
        return body.get("accessToken").asText();
    }

    @Test
    void rejectsPaymentWithoutToken() throws Exception {
        assertThat(post("/api/payments", paymentBody("SEC-1"), null).statusCode()).isEqualTo(401);
    }

    @Test
    void rejectsPaymentWithMalformedToken() throws Exception {
        assertThat(post("/api/payments", paymentBody("SEC-2"), "not-a-jwt").statusCode()).isEqualTo(401);
    }

    @Test
    void acceptsPaymentWithIssuedToken() throws Exception {
        String token = obtainToken();

        HttpResponse<String> response = post("/api/payments", paymentBody("SEC-3"), token);

        assertThat(response.statusCode()).isEqualTo(200);
        JsonNode body = objectMapper.readTree(response.body());
        assertThat(body.get("status").asText()).isEqualTo("SUCCESS");
        assertThat(body.get("corebankReference").asText()).startsWith("CB");
    }

    @Test
    void allowsSwaggerAndHealthWithoutToken() throws Exception {
        assertThat(get("/actuator/health").statusCode()).isEqualTo(200);
        assertThat(get("/v3/api-docs").statusCode()).isEqualTo(200);
    }

    @Test
    void rejectsTransactionLookupWithoutToken() throws Exception {
        assertThat(get("/api/payments/11111111-2222-3333-4444-555555555555").statusCode()).isEqualTo(401);
    }
}

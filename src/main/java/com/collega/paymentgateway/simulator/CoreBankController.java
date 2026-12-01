package com.collega.paymentgateway.simulator;

import com.collega.paymentgateway.integration.corebank.dto.DebitRequest;
import com.collega.paymentgateway.integration.corebank.dto.DebitResponse;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.UUID;

@RestController
@Profile("local")
@RequestMapping("/api/corebank")
public class CoreBankController {

    private static final BigDecimal MAX_DEBIT_AMOUNT = new BigDecimal("10000000");

    @PostMapping("/debit")
    public ResponseEntity<DebitResponse> debit(@RequestBody DebitRequest request) {
        if (isInsufficientBalance(request)) {
            return ResponseEntity.status(HttpStatus.UNPROCESSABLE_ENTITY)
                    .body(new DebitResponse(null, "INSUFFICIENT_BALANCE"));
        }
        return ResponseEntity.ok(new DebitResponse(reference("CB"), "SUCCESS"));
    }

    private boolean isInsufficientBalance(DebitRequest request) {
        String account = request.account();
        BigDecimal amount = request.amount();
        if (account != null && account.startsWith("000")) {
            return true;
        }
        return amount != null && amount.compareTo(MAX_DEBIT_AMOUNT) > 0;
    }

    private String reference(String prefix) {
        return prefix + UUID.randomUUID().toString().replace("-", "").substring(0, 12).toUpperCase();
    }
}

package com.collega.paymentgateway.simulator;

import com.collega.paymentgateway.integration.corebank.dto.DebitRequest;
import com.collega.paymentgateway.integration.corebank.dto.DebitResponse;
import org.springframework.context.annotation.Profile;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@Profile("local")
@RequestMapping("/api/corebank")
public class CoreBankController {

    @PostMapping("/debit")
    public ResponseEntity<DebitResponse> debit(@RequestBody DebitRequest request) {
        return ResponseEntity.ok(new DebitResponse(reference("CB"), "SUCCESS"));
    }

    private String reference(String prefix) {
        return prefix + UUID.randomUUID().toString().replace("-", "").substring(0, 12).toUpperCase();
    }
}

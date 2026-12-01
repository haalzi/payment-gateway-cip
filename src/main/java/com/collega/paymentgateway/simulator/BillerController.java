package com.collega.paymentgateway.simulator;

import com.collega.paymentgateway.integration.biller.dto.BillerRequest;
import com.collega.paymentgateway.integration.biller.dto.BillerResponse;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@Profile("local")
@RequestMapping("/api/biller")
public class BillerController {

    @PostMapping("/pay")
    public ResponseEntity<BillerResponse> pay(@RequestBody BillerRequest request) {
        if (request.orderId() != null && request.orderId().toUpperCase().contains("FAIL")) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(new BillerResponse(null, "BILLER_FAILED"));
        }
        return ResponseEntity.ok(new BillerResponse(reference(), "SUCCESS"));
    }

    private String reference() {
        return "BILLER" + UUID.randomUUID().toString().replace("-", "").substring(0, 12).toUpperCase();
    }
}

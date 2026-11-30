package com.collega.paymentgateway.integration.biller;

import com.collega.paymentgateway.integration.biller.dto.BillerRequest;
import com.collega.paymentgateway.integration.biller.dto.BillerResponse;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

@FeignClient(name = "biller", url = "${app.biller.url}")
public interface BillerClient {

    @PostMapping("/api/biller/pay")
    BillerResponse pay(@RequestBody BillerRequest request);
}

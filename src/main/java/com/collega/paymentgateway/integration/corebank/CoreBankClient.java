package com.collega.paymentgateway.integration.corebank;

import com.collega.paymentgateway.integration.corebank.dto.DebitRequest;
import com.collega.paymentgateway.integration.corebank.dto.DebitResponse;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

@FeignClient(name = "corebank", url = "${app.corebank.url}")
public interface CoreBankClient {

    @PostMapping("/api/corebank/debit")
    DebitResponse debit(@RequestBody DebitRequest request);
}

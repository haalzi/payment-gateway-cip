package com.collega.paymentgateway.config;

import com.collega.paymentgateway.exception.ErrorCode;
import com.collega.paymentgateway.exception.IntegrationException;
import feign.Response;
import feign.codec.ErrorDecoder;
import org.springframework.http.HttpStatus;

public class FeignErrorDecoder implements ErrorDecoder {

    private final ErrorDecoder defaultDecoder = new ErrorDecoder.Default();

    @Override
    public Exception decode(String methodKey, Response response) {
        HttpStatus status = HttpStatus.resolve(response.status());
        boolean clientError = status != null && status.is4xxClientError();

        if (methodKey.startsWith("CoreBankClient")) {
            return new IntegrationException(
                    clientError ? ErrorCode.COREBANK_REJECTED : ErrorCode.COREBANK_UNAVAILABLE,
                    "Core banking call failed with status " + response.status());
        }

        if (methodKey.startsWith("BillerClient")) {
            return new IntegrationException(
                    clientError ? ErrorCode.BILLER_REJECTED : ErrorCode.BILLER_UNAVAILABLE,
                    "Biller call failed with status " + response.status());
        }

        return defaultDecoder.decode(methodKey, response);
    }
}

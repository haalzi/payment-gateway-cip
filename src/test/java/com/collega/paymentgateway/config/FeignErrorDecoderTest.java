package com.collega.paymentgateway.config;

import com.collega.paymentgateway.exception.ErrorCode;
import com.collega.paymentgateway.exception.IntegrationException;
import feign.Request;
import feign.Response;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.Collections;

import static org.assertj.core.api.Assertions.assertThat;

class FeignErrorDecoderTest {

    private final FeignErrorDecoder decoder = new FeignErrorDecoder();

    private Response response(int status) {
        Request request = Request.create(
                Request.HttpMethod.POST,
                "http://localhost/api",
                Collections.emptyMap(),
                null,
                StandardCharsets.UTF_8,
                null);
        return Response.builder()
                .status(status)
                .reason("reason")
                .request(request)
                .headers(Collections.emptyMap())
                .build();
    }

    @Test
    void mapsCoreBankClientErrorToRejected() {
        Exception exception = decoder.decode("CoreBankClient#debit(DebitRequest)", response(422));

        assertThat(exception).isInstanceOf(IntegrationException.class);
        assertThat(((IntegrationException) exception).getErrorCode()).isEqualTo(ErrorCode.COREBANK_REJECTED);
    }

    @Test
    void mapsCoreBankServerErrorToUnavailable() {
        Exception exception = decoder.decode("CoreBankClient#debit(DebitRequest)", response(503));

        assertThat(((IntegrationException) exception).getErrorCode()).isEqualTo(ErrorCode.COREBANK_UNAVAILABLE);
    }

    @Test
    void mapsBillerClientErrorToRejected() {
        Exception exception = decoder.decode("BillerClient#pay(BillerRequest)", response(400));

        assertThat(((IntegrationException) exception).getErrorCode()).isEqualTo(ErrorCode.BILLER_REJECTED);
    }

    @Test
    void mapsBillerServerErrorToUnavailable() {
        Exception exception = decoder.decode("BillerClient#pay(BillerRequest)", response(500));

        assertThat(((IntegrationException) exception).getErrorCode()).isEqualTo(ErrorCode.BILLER_UNAVAILABLE);
    }

    @Test
    void delegatesUnknownClientToDefaultDecoder() {
        Exception exception = decoder.decode("OtherClient#call()", response(500));

        assertThat(exception).isNotInstanceOf(IntegrationException.class);
    }
}

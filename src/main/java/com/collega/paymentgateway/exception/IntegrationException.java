package com.collega.paymentgateway.exception;

public class IntegrationException extends RuntimeException {

    private final ErrorCode errorCode;

    public IntegrationException(ErrorCode errorCode, String message) {
        super(message);
        this.errorCode = errorCode;
    }

    public IntegrationException(ErrorCode errorCode, String message, Throwable cause) {
        super(message, cause);
        this.errorCode = errorCode;
    }

    public ErrorCode getErrorCode() {
        return errorCode;
    }
}

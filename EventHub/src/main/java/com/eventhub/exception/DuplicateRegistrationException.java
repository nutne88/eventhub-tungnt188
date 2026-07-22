package com.eventhub.exception;

import org.springframework.http.HttpStatus;

public class DuplicateRegistrationException extends ApiException {
    public DuplicateRegistrationException(String message) {
        super(HttpStatus.CONFLICT, ErrorCode.DUPLICATE_REGISTRATION, message);
    }
}

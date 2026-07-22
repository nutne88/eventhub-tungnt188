package com.eventhub.exception;

import org.springframework.http.HttpStatus;

public class DuplicateEmailException extends ApiException {
    public DuplicateEmailException(String message) {
        super(HttpStatus.CONFLICT, ErrorCode.DUPLICATE_EMAIL, message);
    }
}

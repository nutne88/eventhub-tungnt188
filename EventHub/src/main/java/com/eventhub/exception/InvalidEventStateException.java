package com.eventhub.exception;

import org.springframework.http.HttpStatus;

public class InvalidEventStateException extends ApiException {
    public InvalidEventStateException(String message) {
        super(HttpStatus.CONFLICT, ErrorCode.INVALID_EVENT_STATE, message);
    }
}

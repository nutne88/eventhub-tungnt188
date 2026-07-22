package com.eventhub.exception;

import org.springframework.http.HttpStatus;

public class EventFullException extends ApiException {
    public EventFullException(String message) {
        super(HttpStatus.CONFLICT, ErrorCode.EVENT_FULL, message);
    }
}

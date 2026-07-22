package com.eventhub.exception;

import org.springframework.http.HttpStatus;

/** Thrown when a request is well-formed JSON but omits data required for this specific role (e.g. an EVENT_ADMIN registering on behalf of a participant without naming one). */
public class MissingRequestDataException extends ApiException {
    public MissingRequestDataException(String message) {
        super(HttpStatus.BAD_REQUEST, ErrorCode.MALFORMED_REQUEST, message);
    }
}

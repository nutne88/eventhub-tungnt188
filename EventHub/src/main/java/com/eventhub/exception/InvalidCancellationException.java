package com.eventhub.exception;

import org.springframework.http.HttpStatus;

/**
 * Thrown when a cancellation cannot proceed: the registration does not belong to
 * the event in the path, or it is already CANCELLED. Repeating a cancellation on
 * an already-cancelled registration is documented as a 409, not a silent no-op,
 * so it can never restore more than one seat.
 */
public class InvalidCancellationException extends ApiException {
    public InvalidCancellationException(String message) {
        super(HttpStatus.CONFLICT, ErrorCode.INVALID_CANCELLATION, message);
    }
}

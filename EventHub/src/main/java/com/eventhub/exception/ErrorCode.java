package com.eventhub.exception;

/** Stable, machine-readable error codes returned in the error response body. */
public enum ErrorCode {
    RESOURCE_NOT_FOUND,
    DUPLICATE_EMAIL,
    DUPLICATE_REGISTRATION,
    INVALID_EVENT_STATE,
    EVENT_FULL,
    INVALID_CANCELLATION,
    VALIDATION_FAILED,
    MALFORMED_REQUEST,
    AUTHENTICATION_FAILED,
    ACCESS_DENIED,
    INTERNAL_ERROR
}

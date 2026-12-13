package com.scheduler.exception;

/** Thrown when user input breaks a rule. Handlers turn it into HTTP 400. */
public class ValidationException extends RuntimeException {
    public ValidationException(String message) {
        super(message);
    }
}

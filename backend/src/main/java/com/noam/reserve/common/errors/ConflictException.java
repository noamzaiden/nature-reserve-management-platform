package com.noam.reserve.common.errors;

// Thrown when a request clashes with data that already exists
public class ConflictException extends RuntimeException {

    public ConflictException(String message) {
        super(message);
    }
}

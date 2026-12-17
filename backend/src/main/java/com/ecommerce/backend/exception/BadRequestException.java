package com.ecommerce.backend.exception;

/** A request the client can fix (out of stock, empty cart, duplicate email...). Returned as HTTP 400. */
public class BadRequestException extends RuntimeException {

    public BadRequestException(String message) {
        super(message);
    }
}

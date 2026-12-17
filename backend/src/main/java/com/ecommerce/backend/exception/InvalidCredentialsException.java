package com.ecommerce.backend.exception;

/** Wrong email or password at login. Returned as HTTP 401. */
public class InvalidCredentialsException extends RuntimeException {

    public InvalidCredentialsException() {
        super("Invalid email or password");
    }
}

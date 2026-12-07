package com.restaurant.pos.exception;

public class PersistenceException extends PosException {
    public PersistenceException(String message, Throwable cause) {
        super(message, cause);
    }
}

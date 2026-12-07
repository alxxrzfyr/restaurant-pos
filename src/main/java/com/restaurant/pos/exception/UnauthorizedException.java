package com.restaurant.pos.exception;

public class UnauthorizedException extends PosException {
    public UnauthorizedException(String message) {
        super(message);
    }
}

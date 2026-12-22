package com.kehribar.hotel.exception;

/** A rule was broken. The message is shown to the user, so it is written in Turkish. */
public class BusinessException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public BusinessException(String message) {
        super(message);
    }
}

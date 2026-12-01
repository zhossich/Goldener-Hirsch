package com.goldenerhirsch.exception;

// Сұраудағы email, уақыт немесе орын қате болса, web қабаты 400 қайтарады.
public class InvalidBookingException extends RuntimeException {
    public InvalidBookingException(String message) {
        super(message);
    }
}

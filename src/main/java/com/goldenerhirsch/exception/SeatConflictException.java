package com.goldenerhirsch.exception;

// Орын бос болмаса немесе сұраудың мазмұны өзгерсе, web қабаты 409 қайтарады.
public class SeatConflictException extends RuntimeException {
    public SeatConflictException(String message) {
        super(message);
    }
}

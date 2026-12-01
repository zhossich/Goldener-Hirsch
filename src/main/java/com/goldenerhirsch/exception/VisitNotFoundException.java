package com.goldenerhirsch.exception;

// Кодпен визит табылмаса, web қабаты 404 қайтарады.
public class VisitNotFoundException extends RuntimeException {
    public VisitNotFoundException(String message) {
        super(message);
    }
}

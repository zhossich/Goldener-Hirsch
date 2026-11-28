package com.goldenerhirsch.model;

public record Seat(String id, int tableId, int number) {

    public Seat {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("Seat id must not be blank");
        }
        if (tableId <= 0 ) {
            throw new IllegalArgumentException("Table id must be positive");
        }
        if (number <= 0 ) {
            throw new IllegalArgumentException("Seat number must be positive");
        }
    }
}

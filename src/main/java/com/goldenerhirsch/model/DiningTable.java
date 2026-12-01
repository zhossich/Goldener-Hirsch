package com.goldenerhirsch.model;
import java.util.List;

// Егер үстелде төрт орын болса, capacity() төртті қайтарады.
public record DiningTable(int id, String name, List<Seat> seats) {

    public DiningTable {
        if ( id <= 0) {
            throw new IllegalArgumentException("Table id must be positive");
        }
        if ( name == null || name.isBlank()) {
            throw new IllegalArgumentException("Table name must not be blank");
        }
        if (seats == null || seats.isEmpty()) {
            throw new IllegalArgumentException("Table must have at least one seat");
        }
        // Бастапқы тізімді кейін өзгертсе де, осы үстелдің орындары сақталады.
        seats = List.copyOf(seats);
    }

    public int capacity() {
        return seats.size();
    }
}

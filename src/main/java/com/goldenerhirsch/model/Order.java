package com.goldenerhirsch.model;
import java.util.List;

public record Order(String code, String visitCode, List<OrderItem> items, String instructions, long createdAtEpochMs) {
    // items бос болса, тапсырыстың өзін құру мүмкін емес.
    public Order {
        if ( code == null || code.isBlank()) {
            throw new IllegalArgumentException("Order code must not be blank");
        }
        if ( visitCode == null || visitCode.isBlank()) {
            throw new IllegalArgumentException("Visit code must not be blank");
        }
        if ( items == null || items.isEmpty()) {
            throw new IllegalArgumentException("Order must have at least one item");
        }
        if (instructions == null) {
            instructions = "";
        }
        if (instructions.length() > 400) {
            throw new IllegalArgumentException("Instructions must be at most 400 characters");
        }
        items = List.copyOf(items);
    }
    // Әр жолдың сомасын бір рет қосамыз. 2 × 600 және 1 × 700 болса, нәтиже 1900.
    public int totalCents() {
        int sum = 0;
        for (OrderItem item : items) {
            sum += item.lineTotalCents();
        }
        return sum;
    }
}

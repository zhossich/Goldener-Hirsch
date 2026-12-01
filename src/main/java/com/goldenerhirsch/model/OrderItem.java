package com.goldenerhirsch.model;

public record OrderItem(String dishId, String dishName, int unitPriceCents, int quantity) {
    public OrderItem {
        if (dishId == null || dishId.isBlank()) {
            throw new IllegalArgumentException("Dish id must not be blank");
        }
        if (dishName == null || dishName.isBlank()) {
            throw new IllegalArgumentException("Dish name must not be blank");
        }
        if (unitPriceCents <= 0) {
            throw new IllegalArgumentException("Unit price must be positive");
        }
        if (quantity < 1 || quantity > 12) {
            throw new IllegalArgumentException("Quantity must be between 1 and 12");
        }
    }
    // Бір эспрессо 600 цент болса, үш эспрессоның жолдық сомасы 1800 цент.
    public int lineTotalCents() {
        return unitPriceCents * quantity;
    }
}

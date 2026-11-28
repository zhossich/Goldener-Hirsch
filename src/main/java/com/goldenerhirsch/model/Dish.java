package com.goldenerhirsch.model;

public record Dish (String id, String category, String name, int priceCents) {

    public Dish {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("Dish id must not be blank");
        }
        if (category == null || category.isBlank()) {
            throw new IllegalArgumentException("Dish category must not be blank");
        }
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Dish name must not be blank");
        }
        if (priceCents <= 0) {
            throw new IllegalArgumentException("Dish price must be positive");
        }
    }
}
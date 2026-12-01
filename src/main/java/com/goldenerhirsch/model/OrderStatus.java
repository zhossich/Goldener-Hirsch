package com.goldenerhirsch.model;

// Java ішінде enum қолданамыз. Браузер әр күйді label() жолы арқылы таниды.
public enum OrderStatus {
    SCHEDULED("Scheduled"),
    RECEIVED("Received"),
    PREPARING("Preparing"),
    READY("Ready");

    private final String label;

    OrderStatus(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}

package com.kehribar.hotel.domain;

public enum PaymentMethod {
    CARD("Kredi kartı"),
    CASH("Nakit"),
    TRANSFER("Havale / EFT");

    private final String label;

    PaymentMethod(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}

package com.kehribar.hotel.domain;

/** Status of a room today. It is always derived from reservations, never stored. */
public enum RoomStatus {
    AVAILABLE("Müsait"),
    RESERVED("Rezerve"),
    OCCUPIED("Dolu");

    private final String label;

    RoomStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}

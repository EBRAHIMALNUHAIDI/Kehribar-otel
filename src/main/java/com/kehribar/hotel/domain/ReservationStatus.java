package com.kehribar.hotel.domain;

/** Life cycle of a reservation. The label is what the user sees. */
public enum ReservationStatus {
    CONFIRMED("Onaylandı"),
    CHECKED_IN("Konaklıyor"),
    CHECKED_OUT("Çıkış yaptı"),
    CANCELLED("İptal edildi");

    private final String label;

    ReservationStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}

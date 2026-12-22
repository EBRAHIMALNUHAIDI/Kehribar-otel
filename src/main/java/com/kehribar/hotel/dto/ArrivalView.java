package com.kehribar.hotel.dto;

/** A confirmed reservation waiting at the desk. */
public record ArrivalView(ReservationView reservation, boolean canCheckIn, String note) {
}

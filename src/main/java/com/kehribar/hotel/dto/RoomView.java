package com.kehribar.hotel.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * One slot of the front desk key board.
 * billNights and billTotal show what the guest would pay when leaving today.
 */
public record RoomView(int number, int floor, String type, BigDecimal nightlyRate, int capacity,
                       String status, String statusLabel, Long reservationId, String guestName,
                       LocalDate checkIn, LocalDate checkOut, Long billNights, BigDecimal billTotal,
                       LocalDate nextArrival) {
}

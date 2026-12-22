package com.kehribar.hotel.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

import com.kehribar.hotel.domain.Reservation;

public record ReservationView(Long id, String code, String guestName, String phone, int guestCount,
                              int roomNumber, String roomType, LocalDate checkIn, LocalDate checkOut,
                              long nights, BigDecimal nightlyRate, BigDecimal totalPrice,
                              String status, String statusLabel) {

    public static ReservationView from(Reservation r) {
        return new ReservationView(r.getId(), r.getCode(), r.getGuestName(), r.getPhone(), r.getGuestCount(),
                r.getRoom().getNumber(), r.getRoom().getType().getName(), r.getCheckIn(), r.getCheckOut(),
                r.nightsUntil(r.getCheckOut()), r.getNightlyRate(), r.getTotalPrice(),
                r.getStatus().name(), r.getStatus().getLabel());
    }
}

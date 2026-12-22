package com.kehribar.hotel.domain;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/** A booking of one room. The check-out day itself is not a paid night. */
@Entity
@Table(name = "reservations", indexes = {
        @Index(name = "idx_reservation_room", columnList = "room_id"),
        @Index(name = "idx_reservation_dates", columnList = "check_in, check_out")
})
public class Reservation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 12)
    private String code;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "room_id", nullable = false)
    private Room room;

    @Column(name = "guest_name", nullable = false, length = 100)
    private String guestName;

    @Column(nullable = false, length = 30)
    private String phone;

    @Column(length = 120)
    private String email;

    @Column(name = "guest_count", nullable = false)
    private int guestCount;

    @Column(name = "check_in", nullable = false)
    private LocalDate checkIn;

    @Column(name = "check_out", nullable = false)
    private LocalDate checkOut;

    /** Rate at the time of booking, so later price changes do not alter old bookings. */
    @Column(name = "nightly_rate", nullable = false, precision = 12, scale = 2)
    private BigDecimal nightlyRate;

    @Column(name = "total_price", nullable = false, precision = 12, scale = 2)
    private BigDecimal totalPrice;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 20)
    private ReservationStatus status;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "payment_method", length = 20)
    private PaymentMethod paymentMethod;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    protected Reservation() {
    }

    public Reservation(String code, Room room, String guestName, String phone, String email,
                       int guestCount, LocalDate checkIn, LocalDate checkOut,
                       BigDecimal nightlyRate, ReservationStatus status, LocalDateTime createdAt) {
        this.code = code;
        this.room = room;
        this.guestName = guestName;
        this.phone = phone;
        this.email = email;
        this.guestCount = guestCount;
        this.checkIn = checkIn;
        this.checkOut = checkOut;
        this.nightlyRate = nightlyRate;
        this.status = status;
        this.createdAt = createdAt;
        this.totalPrice = priceUntil(checkOut);
    }

    /** Price of the stay if the guest leaves on the given day. At least one night is charged. */
    public BigDecimal priceUntil(LocalDate departure) {
        return nightlyRate.multiply(BigDecimal.valueOf(nightsUntil(departure)));
    }

    public long nightsUntil(LocalDate departure) {
        return Math.max(1, ChronoUnit.DAYS.between(checkIn, departure));
    }

    /**
     * First day on which the room is free again. A guest who should have left before
     * today but is still in the room also blocks tonight.
     */
    public LocalDate blockedUntil(LocalDate today) {
        if (status == ReservationStatus.CHECKED_IN && checkOut.isBefore(today)) {
            return today.plusDays(1);
        }
        return checkOut;
    }

    public boolean blocks(LocalDate from, LocalDate to, LocalDate today) {
        boolean active = status == ReservationStatus.CONFIRMED || status == ReservationStatus.CHECKED_IN;
        return active && checkIn.isBefore(to) && blockedUntil(today).isAfter(from);
    }

    public void markCheckedIn() {
        this.status = ReservationStatus.CHECKED_IN;
    }

    /** Closes the stay and charges the nights that were really used. */
    public void markCheckedOut(LocalDate today, PaymentMethod method) {
        this.checkOut = checkIn.plusDays(nightsUntil(today));
        this.totalPrice = priceUntil(this.checkOut);
        this.paymentMethod = method;
        this.status = ReservationStatus.CHECKED_OUT;
    }

    public void markCancelled() {
        this.status = ReservationStatus.CANCELLED;
    }

    public Long getId() {
        return id;
    }

    public String getCode() {
        return code;
    }

    public Room getRoom() {
        return room;
    }

    public String getGuestName() {
        return guestName;
    }

    public String getPhone() {
        return phone;
    }

    public String getEmail() {
        return email;
    }

    public int getGuestCount() {
        return guestCount;
    }

    public LocalDate getCheckIn() {
        return checkIn;
    }

    public LocalDate getCheckOut() {
        return checkOut;
    }

    public BigDecimal getNightlyRate() {
        return nightlyRate;
    }

    public BigDecimal getTotalPrice() {
        return totalPrice;
    }

    public ReservationStatus getStatus() {
        return status;
    }

    public PaymentMethod getPaymentMethod() {
        return paymentMethod;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}

package com.kehribar.hotel.dto;

import java.time.LocalDate;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Data sent by the booking form on the customer page. */
public record BookingRequest(
        @NotNull(message = "Oda tipini seçin.") Long roomTypeId,
        @NotNull(message = "Giriş tarihini seçin.") LocalDate checkIn,
        @NotNull(message = "Çıkış tarihini seçin.") LocalDate checkOut,
        @Min(value = 1, message = "En az 1 misafir seçin.") int guestCount,
        @NotBlank(message = "Ad ve soyadınızı yazın.")
        @Size(max = 100, message = "Ad soyad en fazla 100 karakter olabilir.") String guestName,
        @NotBlank(message = "Telefon numaranızı yazın.")
        @Pattern(regexp = "^$|^\\+?[0-9 ()-]{10,20}$", message = "Telefonu 0555 000 00 00 biçiminde yazın.") String phone,
        @NotBlank(message = "E-posta adresinizi yazın.")
        @Size(max = 120, message = "E-posta en fazla 120 karakter olabilir.")
        @Email(message = "E-posta adresini kontrol edin.") String email) {
}

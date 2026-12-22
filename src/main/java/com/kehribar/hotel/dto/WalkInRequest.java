package com.kehribar.hotel.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Data sent by the front desk when a guest arrives without a reservation. */
public record WalkInRequest(
        @NotBlank(message = "Misafirin adını ve soyadını yazın.")
        @Size(max = 100, message = "Ad soyad en fazla 100 karakter olabilir.") String guestName,
        @NotBlank(message = "Telefon numarasını yazın.")
        @Pattern(regexp = "^$|^\\+?[0-9 ()-]{10,20}$", message = "Telefonu 0555 000 00 00 biçiminde yazın.") String phone,
        @Min(value = 1, message = "En az 1 misafir seçin.") int guestCount,
        @Min(value = 1, message = "En az 1 gece seçin.")
        @Max(value = 30, message = "En fazla 30 gece seçilebilir.") int nights) {
}

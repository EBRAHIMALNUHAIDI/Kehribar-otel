package com.kehribar.hotel.dto;

import com.kehribar.hotel.domain.PaymentMethod;

import jakarta.validation.constraints.NotNull;

public record CheckOutRequest(
        @NotNull(message = "Ödeme yöntemini seçin.") PaymentMethod paymentMethod) {
}

package com.kehribar.hotel.dto;

import java.math.BigDecimal;

/** Free rooms and total price of one category for the selected dates. */
public record AvailabilityView(Long roomTypeId, int availableRooms, long nights, BigDecimal totalPrice) {
}

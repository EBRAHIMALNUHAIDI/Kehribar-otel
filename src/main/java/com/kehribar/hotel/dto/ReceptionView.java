package com.kehribar.hotel.dto;

import java.time.LocalDate;
import java.util.List;

public record ReceptionView(LocalDate today, int available, int reserved, int occupied,
                            List<RoomView> rooms, List<ArrivalView> arrivals) {
}

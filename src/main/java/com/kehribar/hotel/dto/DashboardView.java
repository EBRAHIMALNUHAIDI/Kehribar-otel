package com.kehribar.hotel.dto;

import java.math.BigDecimal;
import java.util.List;

/** Monthly figures. Revenue is counted night by night, up to and including tonight. */
public record DashboardView(String month, List<String> months, BigDecimal revenue,
                            Double revenueChangePercent, BigDecimal expectedRevenue,
                            long bookingCount, long cancelledCount, double occupancyRate,
                            int soldNights, int capacityNights, BigDecimal averageRate,
                            List<Category> categories, List<Day> days,
                            List<ReservationView> latest) {

    public record Category(Long id, String name, int rooms, int soldNights, BigDecimal revenue,
                           double occupancyRate) {
    }

    /** revenueByCategory follows the same order as the categories list. */
    public record Day(int day, List<BigDecimal> revenueByCategory) {
    }
}

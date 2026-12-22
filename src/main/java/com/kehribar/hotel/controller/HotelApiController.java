package com.kehribar.hotel.controller;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.kehribar.hotel.dto.AvailabilityView;
import com.kehribar.hotel.dto.BookingRequest;
import com.kehribar.hotel.dto.CheckOutRequest;
import com.kehribar.hotel.dto.DashboardView;
import com.kehribar.hotel.dto.ReceptionView;
import com.kehribar.hotel.dto.ReservationView;
import com.kehribar.hotel.dto.WalkInRequest;
import com.kehribar.hotel.service.DashboardService;
import com.kehribar.hotel.service.ReservationService;

import jakarta.validation.Valid;

/** JSON endpoints used by the JavaScript on the pages. */
@RestController
@RequestMapping("/api")
public class HotelApiController {

    private final ReservationService reservationService;
    private final DashboardService dashboardService;

    public HotelApiController(ReservationService reservationService, DashboardService dashboardService) {
        this.reservationService = reservationService;
        this.dashboardService = dashboardService;
    }

    @GetMapping("/availability")
    public List<AvailabilityView> availability(
            @RequestParam("checkIn") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate checkIn,
            @RequestParam("checkOut") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate checkOut) {
        return reservationService.findAvailability(checkIn, checkOut);
    }

    @PostMapping("/reservations")
    @ResponseStatus(HttpStatus.CREATED)
    public ReservationView book(@Valid @RequestBody BookingRequest request) {
        return reservationService.book(request);
    }

    @GetMapping("/reception")
    public ReceptionView reception() {
        return reservationService.receptionOverview();
    }

    @PostMapping("/reservations/{id}/check-in")
    public ReservationView checkIn(@PathVariable("id") Long id) {
        return reservationService.checkIn(id);
    }

    @PostMapping("/reservations/{id}/check-out")
    public ReservationView checkOut(@PathVariable("id") Long id, @Valid @RequestBody CheckOutRequest request) {
        return reservationService.checkOut(id, request.paymentMethod());
    }

    @PostMapping("/reservations/{id}/cancel")
    public ReservationView cancel(@PathVariable("id") Long id) {
        return reservationService.cancel(id);
    }

    @PostMapping("/rooms/{number}/walk-in")
    @ResponseStatus(HttpStatus.CREATED)
    public ReservationView walkIn(@PathVariable("number") int number, @Valid @RequestBody WalkInRequest request) {
        return reservationService.walkIn(number, request);
    }

    @GetMapping("/dashboard")
    public DashboardView dashboard(
            @RequestParam(name = "month", required = false) @DateTimeFormat(pattern = "yyyy-MM") YearMonth month) {
        return dashboardService.monthlyReport(month);
    }
}

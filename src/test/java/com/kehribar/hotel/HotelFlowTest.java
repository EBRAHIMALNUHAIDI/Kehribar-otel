package com.kehribar.hotel;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import com.kehribar.hotel.domain.PaymentMethod;
import com.kehribar.hotel.domain.RoomType;
import com.kehribar.hotel.dto.BookingRequest;
import com.kehribar.hotel.dto.DashboardView;
import com.kehribar.hotel.dto.ReceptionView;
import com.kehribar.hotel.dto.ReservationView;
import com.kehribar.hotel.dto.RoomView;
import com.kehribar.hotel.dto.WalkInRequest;
import com.kehribar.hotel.exception.BusinessException;
import com.kehribar.hotel.service.DashboardService;
import com.kehribar.hotel.service.ReservationService;

@SpringBootTest
class HotelFlowTest {

    @Autowired
    private ReservationService service;

    @Autowired
    private DashboardService dashboard;

    @Test
    void bookingReducesAvailabilityUntilSoldOut() {
        LocalDate in = service.today().plusDays(60);
        LocalDate out = in.plusDays(2);
        RoomType type = typeNamed("Kehribar Süit");

        assertThat(freeRooms(type, in, out)).isEqualTo(3);
        ReservationView saved = service.book(request(type, in, out));
        assertThat(saved.totalPrice()).isEqualByComparingTo("59000");
        assertThat(freeRooms(type, in, out)).isEqualTo(2);

        service.book(request(type, in, out));
        service.book(request(type, in, out));
        assertThatThrownBy(() -> service.book(request(type, in, out))).isInstanceOf(BusinessException.class);

        // The check-out day is free for the next guest.
        assertThat(freeRooms(type, out, out.plusDays(1))).isEqualTo(3);
        service.cancel(saved.id());
        assertThat(freeRooms(type, in, out)).isEqualTo(1);
    }

    @Test
    void lastRoomIsSoldOnlyOnceWhenTwoPeopleBookTogether() throws Exception {
        LocalDate in = service.today().plusDays(90);
        RoomType type = typeNamed("Kral Dairesi");
        Callable<Boolean> attempt = () -> {
            try {
                service.book(request(type, in, in.plusDays(1)));
                return true;
            } catch (BusinessException soldOut) {
                return false;
            }
        };
        ExecutorService pool = Executors.newFixedThreadPool(6);
        List<Future<Boolean>> results = pool.invokeAll(List.of(attempt, attempt, attempt, attempt, attempt, attempt));
        pool.shutdown();
        int sold = 0;
        for (Future<Boolean> result : results) {
            sold += result.get() ? 1 : 0;
        }
        assertThat(sold).isEqualTo(1);
    }

    @Test
    void walkInAndCheckOutChangeRoomStatusAtOnce() {
        RoomView free = service.receptionOverview().rooms().stream()
                .filter(room -> room.status().equals("AVAILABLE") && room.nextArrival() == null)
                .findFirst().orElseThrow();
        int availableBefore = service.receptionOverview().available();

        ReservationView stay = service.walkIn(free.number(), new WalkInRequest("Deneme Misafir", "0555 000 00 00", 1, 2));
        ReceptionView afterCheckIn = service.receptionOverview();
        assertThat(afterCheckIn.available()).isEqualTo(availableBefore - 1);
        assertThatThrownBy(() -> service.walkIn(free.number(),
                new WalkInRequest("Başka Misafir", "0555 000 00 00", 1, 1))).isInstanceOf(BusinessException.class);

        ReservationView closed = service.checkOut(stay.id(), PaymentMethod.CASH);
        assertThat(closed.totalPrice()).isEqualByComparingTo(free.nightlyRate());
        assertThat(service.receptionOverview().available()).isEqualTo(availableBefore);
        assertThatThrownBy(() -> service.checkOut(stay.id(), PaymentMethod.CASH)).isInstanceOf(BusinessException.class);
    }

    @Test
    void chartsAddUpToTheMonthlyTotal() {
        DashboardView view = dashboard.monthlyReport(null);
        BigDecimal byDay = view.days().stream()
                .flatMap(day -> day.revenueByCategory().stream())
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal byCategory = view.categories().stream()
                .map(DashboardView.Category::revenue)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        assertThat(view.revenue()).isPositive();
        assertThat(byDay).isEqualByComparingTo(view.revenue());
        assertThat(byCategory).isEqualByComparingTo(view.revenue());
        assertThat(view.occupancyRate()).isBetween(1.0, 100.0);
    }

    private int freeRooms(RoomType type, LocalDate in, LocalDate out) {
        return service.findAvailability(in, out).stream()
                .filter(item -> item.roomTypeId().equals(type.getId()))
                .findFirst().orElseThrow().availableRooms();
    }

    private RoomType typeNamed(String name) {
        return service.listRoomTypes().stream().filter(t -> t.getName().equals(name)).findFirst().orElseThrow();
    }

    private BookingRequest request(RoomType type, LocalDate in, LocalDate out) {
        return new BookingRequest(type.getId(), in, out, 2, "Deneme Misafir", "0555 000 00 00", "deneme@example.com");
    }
}

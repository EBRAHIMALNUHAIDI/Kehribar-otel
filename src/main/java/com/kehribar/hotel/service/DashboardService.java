package com.kehribar.hotel.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.kehribar.hotel.domain.Reservation;
import com.kehribar.hotel.domain.ReservationStatus;
import com.kehribar.hotel.domain.Room;
import com.kehribar.hotel.domain.RoomType;
import com.kehribar.hotel.dto.DashboardView;
import com.kehribar.hotel.dto.ReservationView;
import com.kehribar.hotel.exception.BusinessException;
import com.kehribar.hotel.repository.ReservationRepository;
import com.kehribar.hotel.repository.RoomRepository;
import com.kehribar.hotel.repository.RoomTypeRepository;

/**
 * Monthly report. Each sold night is counted on its own date, so the daily chart,
 * the category chart and the monthly total always add up to the same number.
 */
@Service
public class DashboardService {

    private static final int LATEST_COUNT = 8;

    private final RoomTypeRepository roomTypes;
    private final RoomRepository rooms;
    private final ReservationRepository reservations;
    private final Clock clock;

    public DashboardService(RoomTypeRepository roomTypes, RoomRepository rooms,
                            ReservationRepository reservations, Clock clock) {
        this.roomTypes = roomTypes;
        this.rooms = rooms;
        this.reservations = reservations;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public DashboardView monthlyReport(YearMonth requested) {
        LocalDate today = LocalDate.now(clock);
        YearMonth current = YearMonth.from(today);
        YearMonth month = requested == null ? current : requested;
        if (month.isAfter(current)) {
            throw new BusinessException("Gelecek aylar için rapor oluşturulamaz.");
        }

        List<RoomType> types = roomTypes.findAllByOrderByNightlyRateAsc();
        List<Room> allRooms = rooms.findAllWithType();
        LocalDate start = month.atDay(1);
        LocalDate end = month.plusMonths(1).atDay(1);
        List<Reservation> stays = reservations.findForPeriod(start, end);

        int elapsedDays = month.equals(current) ? today.getDayOfMonth() : month.lengthOfMonth();
        BigDecimal[][] revenue = new BigDecimal[month.lengthOfMonth()][types.size()];
        for (BigDecimal[] row : revenue) {
            Arrays.fill(row, BigDecimal.ZERO);
        }
        int[] nightsByType = new int[types.size()];
        BigDecimal expected = BigDecimal.ZERO;

        for (Reservation stay : stays) {
            int typeIndex = indexOfType(types, stay);
            LocalDate night = stay.getCheckIn().isBefore(start) ? start : stay.getCheckIn();
            LocalDate lastExclusive = earlier(stay.blockedUntil(today), end);
            for (; night.isBefore(lastExclusive); night = night.plusDays(1)) {
                if (isRealised(stay, night, today)) {
                    int dayIndex = night.getDayOfMonth() - 1;
                    revenue[dayIndex][typeIndex] = revenue[dayIndex][typeIndex].add(stay.getNightlyRate());
                    nightsByType[typeIndex]++;
                } else if (!night.isBefore(today)) {
                    expected = expected.add(stay.getNightlyRate());
                }
            }
        }

        List<DashboardView.Day> days = new ArrayList<>();
        BigDecimal[] revenueByType = new BigDecimal[types.size()];
        Arrays.fill(revenueByType, BigDecimal.ZERO);
        for (int d = 0; d < revenue.length; d++) {
            days.add(new DashboardView.Day(d + 1, List.of(revenue[d])));
            for (int t = 0; t < types.size(); t++) {
                revenueByType[t] = revenueByType[t].add(revenue[d][t]);
            }
        }

        BigDecimal total = BigDecimal.ZERO;
        int soldNights = 0;
        List<DashboardView.Category> categories = new ArrayList<>();
        for (int t = 0; t < types.size(); t++) {
            RoomType type = types.get(t);
            int roomCount = (int) allRooms.stream()
                    .filter(room -> room.getType().getId().equals(type.getId())).count();
            total = total.add(revenueByType[t]);
            soldNights += nightsByType[t];
            categories.add(new DashboardView.Category(type.getId(), type.getName(), roomCount,
                    nightsByType[t], revenueByType[t], percent(nightsByType[t], roomCount * elapsedDays)));
        }

        long bookingCount = stays.stream()
                .filter(stay -> YearMonth.from(stay.getCheckIn()).equals(month)).count();
        long cancelled = reservations.countByStatusAndCheckInBetween(
                ReservationStatus.CANCELLED, start, end.minusDays(1));
        BigDecimal averageRate = soldNights == 0 ? BigDecimal.ZERO
                : total.divide(BigDecimal.valueOf(soldNights), 0, RoundingMode.HALF_UP);
        int capacityNights = allRooms.size() * elapsedDays;

        return new DashboardView(month.toString(), listMonths(current), total,
                changePercent(total, previousRevenue(month, current, today)), expected,
                bookingCount, cancelled, percent(soldNights, capacityNights), soldNights, capacityNights,
                averageRate, categories, days,
                reservations.findLatest(PageRequest.of(0, LATEST_COUNT)).stream()
                        .map(ReservationView::from).toList());
    }

    /** Revenue of the month before. For the running month only the same number of days is compared. */
    private BigDecimal previousRevenue(YearMonth month, YearMonth current, LocalDate today) {
        YearMonth previous = month.minusMonths(1);
        LocalDate start = previous.atDay(1);
        LocalDate end = month.atDay(1);
        if (month.equals(current)) {
            end = earlier(end, start.plusDays(today.getDayOfMonth()));
        }
        BigDecimal sum = BigDecimal.ZERO;
        for (Reservation stay : reservations.findForPeriod(start, end)) {
            LocalDate night = stay.getCheckIn().isBefore(start) ? start : stay.getCheckIn();
            LocalDate lastExclusive = earlier(stay.blockedUntil(today), end);
            for (; night.isBefore(lastExclusive); night = night.plusDays(1)) {
                if (isRealised(stay, night, today)) {
                    sum = sum.add(stay.getNightlyRate());
                }
            }
        }
        return sum;
    }

    /** A night is earned when the guest has stayed, or is staying tonight. */
    private boolean isRealised(Reservation stay, LocalDate night, LocalDate today) {
        boolean guestArrived = stay.getStatus() == ReservationStatus.CHECKED_IN
                || stay.getStatus() == ReservationStatus.CHECKED_OUT;
        return guestArrived && !night.isAfter(today);
    }

    private List<String> listMonths(YearMonth current) {
        YearMonth first = reservations.findFirstCheckIn().map(YearMonth::from).orElse(current);
        List<String> months = new ArrayList<>();
        for (YearMonth m = current; !m.isBefore(first) && months.size() < 12; m = m.minusMonths(1)) {
            months.add(m.toString());
        }
        if (months.isEmpty()) {
            months.add(current.toString());
        }
        return months;
    }

    private int indexOfType(List<RoomType> types, Reservation stay) {
        Long typeId = stay.getRoom().getType().getId();
        for (int i = 0; i < types.size(); i++) {
            if (types.get(i).getId().equals(typeId)) {
                return i;
            }
        }
        throw new IllegalStateException("Unknown room type " + typeId);
    }

    private LocalDate earlier(LocalDate a, LocalDate b) {
        return a.isBefore(b) ? a : b;
    }

    private double percent(int part, int whole) {
        if (whole == 0) {
            return 0;
        }
        return Math.min(100.0, Math.round(part * 1000.0 / whole) / 10.0);
    }

    private Double changePercent(BigDecimal now, BigDecimal before) {
        if (before.signum() == 0) {
            return null;
        }
        return Math.round((now.doubleValue() - before.doubleValue()) * 1000.0 / before.doubleValue()) / 10.0;
    }
}

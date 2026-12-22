package com.kehribar.hotel.service;

import java.math.BigDecimal;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import com.kehribar.hotel.domain.PaymentMethod;
import com.kehribar.hotel.domain.Reservation;
import com.kehribar.hotel.domain.ReservationStatus;
import com.kehribar.hotel.domain.Room;
import com.kehribar.hotel.domain.RoomStatus;
import com.kehribar.hotel.domain.RoomType;
import com.kehribar.hotel.dto.ArrivalView;
import com.kehribar.hotel.dto.AvailabilityView;
import com.kehribar.hotel.dto.BookingRequest;
import com.kehribar.hotel.dto.ReceptionView;
import com.kehribar.hotel.dto.ReservationView;
import com.kehribar.hotel.dto.RoomView;
import com.kehribar.hotel.dto.WalkInRequest;
import com.kehribar.hotel.exception.BusinessException;
import com.kehribar.hotel.repository.ReservationRepository;
import com.kehribar.hotel.repository.RoomRepository;
import com.kehribar.hotel.repository.RoomTypeRepository;

/**
 * Booking, check-in and check-out rules.
 * Every write first locks the room category row, so operations on the same category run one by one.
 */
@Service
public class ReservationService {

    private static final int MAX_NIGHTS = 30;
    private static final int MAX_DAYS_AHEAD = 365;
    private static final String CODE_CHARACTERS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";

    private final RoomTypeRepository roomTypes;
    private final RoomRepository rooms;
    private final ReservationRepository reservations;
    private final Clock clock;
    private final SecureRandom random = new SecureRandom();

    public ReservationService(RoomTypeRepository roomTypes, RoomRepository rooms,
                              ReservationRepository reservations, Clock clock) {
        this.roomTypes = roomTypes;
        this.rooms = rooms;
        this.reservations = reservations;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<RoomType> listRoomTypes() {
        return roomTypes.findAllByOrderByNightlyRateAsc();
    }

    public LocalDate today() {
        return LocalDate.now(clock);
    }

    /* ---------- Customer page ---------- */

    @Transactional(readOnly = true)
    public List<AvailabilityView> findAvailability(LocalDate checkIn, LocalDate checkOut) {
        validateDates(checkIn, checkOut);
        long nights = ChronoUnit.DAYS.between(checkIn, checkOut);
        List<Room> allRooms = rooms.findAllWithType();
        List<Reservation> active = reservations.findActive();

        List<AvailabilityView> result = new ArrayList<>();
        for (RoomType type : roomTypes.findAllByOrderByNightlyRateAsc()) {
            List<Room> ofType = allRooms.stream()
                    .filter(room -> room.getType().getId().equals(type.getId()))
                    .toList();
            int free = findFreeRooms(ofType, active, checkIn, checkOut).size();
            BigDecimal total = type.getNightlyRate().multiply(BigDecimal.valueOf(nights));
            result.add(new AvailabilityView(type.getId(), free, nights, total));
        }
        return result;
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public ReservationView book(BookingRequest request) {
        validateDates(request.checkIn(), request.checkOut());
        RoomType type = lockType(request.roomTypeId());
        checkCapacity(type, request.guestCount());

        LocalDate today = today();
        List<Reservation> active = reservations.findActive();
        List<Room> free = findFreeRooms(rooms.findByTypeId(type.getId()), active,
                request.checkIn(), request.checkOut());

        // Prefer a room that is already empty when the guest arrives today.
        Room room = free.stream()
                .min(Comparator.comparing((Room r) -> statusOf(r, active, today) != RoomStatus.AVAILABLE)
                        .thenComparing(Room::getNumber))
                .orElseThrow(() -> new BusinessException("Seçtiğiniz tarihlerde " + type.getName()
                        + " kalmadı. Başka bir tarih ya da oda tipi seçin."));

        Reservation reservation = new Reservation(newCode(), room, clean(request.guestName()),
                clean(request.phone()), clean(request.email()), request.guestCount(),
                request.checkIn(), request.checkOut(), type.getNightlyRate(),
                ReservationStatus.CONFIRMED, LocalDateTime.now(clock));
        return ReservationView.from(reservations.save(reservation));
    }

    /* ---------- Front desk ---------- */

    @Transactional(readOnly = true)
    public ReceptionView receptionOverview() {
        LocalDate today = today();
        List<Reservation> active = reservations.findActive();
        Map<Long, List<Reservation>> byRoom = active.stream()
                .collect(Collectors.groupingBy(r -> r.getRoom().getId()));

        List<RoomView> roomViews = new ArrayList<>();
        int available = 0;
        int reserved = 0;
        int occupied = 0;
        for (Room room : rooms.findAllWithType()) {
            List<Reservation> own = byRoom.getOrDefault(room.getId(), List.of());
            RoomStatus status = statusOf(room, own, today);
            switch (status) {
                case AVAILABLE -> available++;
                case RESERVED -> reserved++;
                case OCCUPIED -> occupied++;
            }
            roomViews.add(toRoomView(room, own, status, today));
        }

        List<ArrivalView> arrivals = active.stream()
                .filter(r -> r.getStatus() == ReservationStatus.CONFIRMED && !r.getCheckIn().isAfter(today))
                .map(r -> toArrivalView(r, byRoom.get(r.getRoom().getId()), today))
                .toList();
        return new ReceptionView(today, available, reserved, occupied, roomViews, arrivals);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public ReservationView checkIn(Long reservationId) {
        Reservation reservation = lockReservation(reservationId);
        LocalDate today = today();
        if (reservation.getStatus() != ReservationStatus.CONFIRMED) {
            throw new BusinessException("Bu rezervasyonun durumu değişmiş: " + reservation.getStatus().getLabel() + ".");
        }
        if (reservation.getCheckIn().isAfter(today)) {
            throw new BusinessException("Giriş tarihi henüz gelmedi.");
        }
        if (!reservation.getCheckOut().isAfter(today)) {
            throw new BusinessException("Rezervasyonun süresi geçmiş. İptal edip yeni giriş açın.");
        }
        if (isOccupied(reservation.getRoom(), reservations.findActive())) {
            throw new BusinessException("Oda " + reservation.getRoom().getNumber()
                    + " hâlâ dolu. Önce odadaki misafirin çıkışını yapın.");
        }
        reservation.markCheckedIn();
        return ReservationView.from(reservation);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public ReservationView checkOut(Long reservationId, PaymentMethod paymentMethod) {
        Reservation reservation = lockReservation(reservationId);
        if (reservation.getStatus() != ReservationStatus.CHECKED_IN) {
            throw new BusinessException("Bu rezervasyonun durumu değişmiş: " + reservation.getStatus().getLabel() + ".");
        }
        reservation.markCheckedOut(today(), paymentMethod);
        return ReservationView.from(reservation);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public ReservationView cancel(Long reservationId) {
        Reservation reservation = lockReservation(reservationId);
        if (reservation.getStatus() != ReservationStatus.CONFIRMED) {
            throw new BusinessException("Yalnızca giriş yapılmamış rezervasyonlar iptal edilebilir.");
        }
        reservation.markCancelled();
        return ReservationView.from(reservation);
    }

    /** Guest without a reservation: creates the booking and checks the guest in at once. */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public ReservationView walkIn(int roomNumber, WalkInRequest request) {
        Long typeId = rooms.findTypeIdByNumber(roomNumber)
                .orElseThrow(() -> new BusinessException("Oda " + roomNumber + " bulunamadı."));
        RoomType type = lockType(typeId);
        checkCapacity(type, request.guestCount());

        Room room = rooms.findByNumber(roomNumber).orElseThrow();
        LocalDate today = today();
        LocalDate checkOut = today.plusDays(request.nights());
        List<Reservation> active = reservations.findActive();

        if (statusOf(room, active, today) != RoomStatus.AVAILABLE) {
            throw new BusinessException("Oda " + roomNumber + " artık müsait değil.");
        }
        active.stream()
                .filter(r -> r.getRoom().getId().equals(room.getId()) && r.blocks(today, checkOut, today))
                .map(Reservation::getCheckIn)
                .min(Comparator.naturalOrder())
                .ifPresent(next -> {
                    throw new BusinessException("Oda " + roomNumber + " en fazla "
                            + ChronoUnit.DAYS.between(today, next) + " gece verilebilir, sonrası rezerve.");
                });

        Reservation reservation = new Reservation(newCode(), room, clean(request.guestName()),
                clean(request.phone()), null, request.guestCount(), today, checkOut,
                type.getNightlyRate(), ReservationStatus.CHECKED_IN, LocalDateTime.now(clock));
        return ReservationView.from(reservations.save(reservation));
    }

    /* ---------- Helpers ---------- */

    private RoomType lockType(Long typeId) {
        return roomTypes.findByIdForUpdate(typeId)
                .orElseThrow(() -> new BusinessException("Seçilen oda tipi bulunamadı."));
    }

    private Reservation lockReservation(Long reservationId) {
        Long typeId = reservations.findTypeIdByReservationId(reservationId)
                .orElseThrow(() -> new BusinessException("Rezervasyon bulunamadı."));
        lockType(typeId);
        return reservations.findById(reservationId)
                .orElseThrow(() -> new BusinessException("Rezervasyon bulunamadı."));
    }

    private void validateDates(LocalDate checkIn, LocalDate checkOut) {
        LocalDate today = today();
        if (checkIn.isBefore(today)) {
            throw new BusinessException("Giriş tarihi bugünden önce olamaz.");
        }
        if (!checkOut.isAfter(checkIn)) {
            throw new BusinessException("Çıkış tarihi giriş tarihinden sonra olmalı.");
        }
        if (ChronoUnit.DAYS.between(checkIn, checkOut) > MAX_NIGHTS) {
            throw new BusinessException("En fazla " + MAX_NIGHTS + " gece rezervasyon yapılabilir.");
        }
        if (ChronoUnit.DAYS.between(today, checkIn) > MAX_DAYS_AHEAD) {
            throw new BusinessException("En fazla bir yıl sonrası için rezervasyon yapılabilir.");
        }
    }

    private void checkCapacity(RoomType type, int guestCount) {
        if (guestCount > type.getCapacity()) {
            throw new BusinessException(type.getName() + " en fazla " + type.getCapacity() + " kişiliktir.");
        }
    }

    private List<Room> findFreeRooms(List<Room> candidates, List<Reservation> active,
                                     LocalDate from, LocalDate to) {
        LocalDate today = today();
        return candidates.stream()
                .filter(room -> active.stream().noneMatch(r ->
                        r.getRoom().getId().equals(room.getId()) && r.blocks(from, to, today)))
                .toList();
    }

    private boolean isOccupied(Room room, List<Reservation> active) {
        return active.stream().anyMatch(r -> r.getStatus() == ReservationStatus.CHECKED_IN
                && r.getRoom().getId().equals(room.getId()));
    }

    private RoomStatus statusOf(Room room, List<Reservation> active, LocalDate today) {
        if (isOccupied(room, active)) {
            return RoomStatus.OCCUPIED;
        }
        boolean blockedTonight = active.stream().anyMatch(r -> r.getRoom().getId().equals(room.getId())
                && r.blocks(today, today.plusDays(1), today));
        return blockedTonight ? RoomStatus.RESERVED : RoomStatus.AVAILABLE;
    }

    private RoomView toRoomView(Room room, List<Reservation> own, RoomStatus status, LocalDate today) {
        Reservation current = null;
        if (status == RoomStatus.OCCUPIED) {
            current = own.stream().filter(r -> r.getStatus() == ReservationStatus.CHECKED_IN)
                    .findFirst().orElse(null);
        } else if (status == RoomStatus.RESERVED) {
            current = own.stream().filter(r -> r.blocks(today, today.plusDays(1), today))
                    .findFirst().orElse(null);
        }
        Reservation shown = current;
        LocalDate nextArrival = own.stream()
                .filter(r -> r != shown && r.getStatus() == ReservationStatus.CONFIRMED
                        && r.getCheckOut().isAfter(today))
                .map(Reservation::getCheckIn)
                .min(Comparator.naturalOrder())
                .orElse(null);
        RoomType type = room.getType();
        boolean occupied = status == RoomStatus.OCCUPIED && current != null;
        return new RoomView(room.getNumber(), room.getFloor(), type.getName(), type.getNightlyRate(),
                type.getCapacity(), status.name(), status.getLabel(),
                current == null ? null : current.getId(),
                current == null ? null : current.getGuestName(),
                current == null ? null : current.getCheckIn(),
                current == null ? null : current.getCheckOut(),
                occupied ? current.nightsUntil(today) : null,
                occupied ? current.priceUntil(today) : null,
                nextArrival);
    }

    private ArrivalView toArrivalView(Reservation r, List<Reservation> sameRoom, LocalDate today) {
        String note = null;
        if (!r.getCheckOut().isAfter(today)) {
            note = "Süresi geçti, misafir gelmedi";
        } else if (isOccupied(r.getRoom(), sameRoom)) {
            note = "Oda hâlâ dolu, önce çıkış yapılmalı";
        }
        return new ArrivalView(ReservationView.from(r), note == null, note);
    }

    private String newCode() {
        String code;
        do {
            StringBuilder builder = new StringBuilder("KP-");
            for (int i = 0; i < 6; i++) {
                builder.append(CODE_CHARACTERS.charAt(random.nextInt(CODE_CHARACTERS.length())));
            }
            code = builder.toString();
        } while (reservations.existsByCode(code));
        return code;
    }

    private String clean(String value) {
        return value.trim().replaceAll("\\s+", " ");
    }
}

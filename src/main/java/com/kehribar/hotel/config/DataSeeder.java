package com.kehribar.hotel.config;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.kehribar.hotel.domain.PaymentMethod;
import com.kehribar.hotel.domain.Reservation;
import com.kehribar.hotel.domain.ReservationStatus;
import com.kehribar.hotel.domain.Room;
import com.kehribar.hotel.domain.RoomType;
import com.kehribar.hotel.repository.ReservationRepository;
import com.kehribar.hotel.repository.RoomRepository;
import com.kehribar.hotel.repository.RoomTypeRepository;

/**
 * Fills an empty database with rooms and about six months of sample stays.
 * Dates are relative to the day of the first start, so the pages never look empty.
 */
@Component
public class DataSeeder implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DataSeeder.class);

    private static final String[] FIRST_NAMES = {"Elif", "Mert", "Zeynep", "Emre", "Defne", "Kerem", "Selin",
            "Burak", "Ayşe", "Onur", "Ceren", "Tolga", "Gizem", "Hakan", "İrem", "Serkan", "Nazlı", "Barış",
            "Pelin", "Oğuz"};
    private static final String[] LAST_NAMES = {"Yılmaz", "Kaya", "Demir", "Şahin", "Çelik", "Yıldız", "Aydın",
            "Öztürk", "Arslan", "Doğan", "Kılıç", "Aslan", "Çetin", "Koç", "Kurt", "Özkan", "Şimşek", "Polat"};

    private final RoomTypeRepository roomTypes;
    private final RoomRepository rooms;
    private final ReservationRepository reservations;
    private final Clock clock;

    /** Fixed seed: every new installation starts with the same picture. */
    private final Random random = new Random(1923);
    private int sequence = 0;

    public DataSeeder(RoomTypeRepository roomTypes, RoomRepository rooms,
                      ReservationRepository reservations, Clock clock) {
        this.roomTypes = roomTypes;
        this.rooms = rooms;
        this.reservations = reservations;
        this.clock = clock;
    }

    @Override
    @Transactional
    public void run(String... args) {
        if (roomTypes.count() > 0) {
            return;
        }
        List<Room> allRooms = createRooms();
        List<Reservation> samples = new ArrayList<>();
        LocalDate today = LocalDate.now(clock);
        for (int i = 0; i < allRooms.size(); i++) {
            addHistory(samples, allRooms.get(i), today);
            addCurrentState(samples, allRooms.get(i), i, today);
        }
        reservations.saveAll(samples);
        log.info("Örnek veriler yüklendi: {} oda, {} rezervasyon.", allRooms.size(), samples.size());
    }

    private List<Room> createRooms() {
        RoomType klasik = type("Klasik Oda",
                "Şehre bakan geniş pencereli, sade döşenmiş bir oda. Kısa iş seyahatleri ve hafta sonu kaçamakları için.",
                "Çift kişilik yatak|Şehir manzarası|Çalışma masası|Yağmur duşu", 9500, 2, 24, "klasik-oda.jpg");
        RoomType deluxe = type("Deluxe Oda",
                "Koyu ahşap paneller, kral boy yatak ve pencere önünde oturma köşesi. Gece ışığı özellikle güzeldir.",
                "Kral boy yatak|Oturma köşesi|Espresso makinesi|Mermer banyo", 13500, 2, 32, "deluxe-oda.jpg");
        RoomType bahce = type("Bahçe Süit",
                "Kendi iç bahçesine açılan, ahşap ağırlıklı zemin kat süiti. Sabah kahvesini kapının önünde içebilirsiniz.",
                "Özel iç bahçe|Kral boy yatak|Giyinme bölümü|Bornoz ve terlik", 18500, 3, 45, "bahce-suit.jpg");
        RoomType junior = type("Junior Süit",
                "Yatak ve oturma alanı aynı mekânda, çalışma masası ayrı köşede. Kapitone puf ve kadife koltuklarla döşendi.",
                "Oturma alanı|Çalışma köşesi|Mini bar|Akşam yatak hazırlığı", 21000, 3, 48, "junior-suit.jpg");
        RoomType kehribar = type("Kehribar Süit",
                "Otele adını veren süit. Yüksek tavan, kapitone kanepe ve boydan perdeler; salon ile yatak bölümü birbirinden ayrılır.",
                "Ayrı salon|Yüksek tavan|Küvet ve duş|Odaya kahvaltı", 29500, 4, 62, "kehribar-suit.jpg");
        RoomType kral = type("Kral Dairesi",
                "Üst katın yarısını kaplayan tek daire. Üç yanı cam, banyosu cam bölmeli, salonunda sekiz kişilik oturma düzeni var.",
                "Panoramik cephe|Geniş salon|Cam bölmeli banyo|Özel karşılama", 54000, 4, 110, "kral-dairesi.jpg");
        roomTypes.saveAll(List.of(klasik, deluxe, bahce, junior, kehribar, kral));

        List<Room> result = new ArrayList<>();
        addRooms(result, bahce, 1, 101, 4);
        addRooms(result, klasik, 2, 201, 6);
        addRooms(result, deluxe, 3, 301, 6);
        addRooms(result, junior, 4, 401, 4);
        addRooms(result, kehribar, 5, 501, 3);
        addRooms(result, kral, 5, 504, 1);
        return rooms.saveAll(result);
    }

    private RoomType type(String name, String description, String features, int rate,
                          int capacity, int size, String image) {
        return new RoomType(name, description, features, BigDecimal.valueOf(rate), capacity, size, image);
    }

    private void addRooms(List<Room> target, RoomType type, int floor, int firstNumber, int count) {
        for (int i = 0; i < count; i++) {
            target.add(new Room(firstNumber + i, floor, type));
        }
    }

    /** Finished stays from the start of the month five months ago until four days ago. */
    private void addHistory(List<Reservation> target, Room room, LocalDate today) {
        LocalDate limit = today.minusDays(4);
        LocalDate cursor = today.minusMonths(5).withDayOfMonth(1).plusDays(random.nextInt(4));
        while (true) {
            int nights = 1 + random.nextInt(5);
            LocalDate end = cursor.plusDays(nights);
            if (end.isAfter(limit)) {
                return;
            }
            boolean cancelled = random.nextInt(100) < 6;
            target.add(reservation(room, cursor, end,
                    cancelled ? ReservationStatus.CANCELLED : ReservationStatus.CHECKED_OUT));
            cursor = end.plusDays(random.nextInt(4));
        }
    }

    /** Gives every room a state for today: free, occupied, leaving today or waiting for a guest. */
    private void addCurrentState(List<Reservation> target, Room room, int index, LocalDate today) {
        switch (index % 8) {
            case 0, 3 -> target.add(reservation(room, today.minusDays(2), today.plusDays(2),
                    ReservationStatus.CHECKED_IN));
            case 5 -> target.add(reservation(room, today.minusDays(3), today, ReservationStatus.CHECKED_IN));
            case 6 -> {
                target.add(reservation(room, today.minusDays(4), today.minusDays(1), ReservationStatus.CHECKED_OUT));
                target.add(reservation(room, today, today.plusDays(3), ReservationStatus.CONFIRMED));
            }
            case 2 -> {
                target.add(reservation(room, today.minusDays(3), today.minusDays(1), ReservationStatus.CHECKED_OUT));
                target.add(reservation(room, today.plusDays(4), today.plusDays(7), ReservationStatus.CONFIRMED));
            }
            default -> target.add(reservation(room, today.minusDays(4), today.minusDays(1),
                    ReservationStatus.CHECKED_OUT));
        }
    }

    private Reservation reservation(Room room, LocalDate checkIn, LocalDate checkOut, ReservationStatus status) {
        sequence++;
        String name = FIRST_NAMES[random.nextInt(FIRST_NAMES.length)] + " "
                + LAST_NAMES[random.nextInt(LAST_NAMES.length)];
        LocalDate bookedOn = checkIn.minusDays(2 + random.nextInt(14));
        LocalDate latestBooking = LocalDate.now(clock).minusDays(1);
        if (bookedOn.isAfter(latestBooking)) {
            bookedOn = latestBooking;
        }
        LocalDateTime createdAt = bookedOn.atTime(9 + random.nextInt(10), random.nextInt(60));
        Reservation reservation = new Reservation(String.format("KP-S%05d", sequence), room, name,
                String.format("0555 000 %02d %02d", sequence / 100 % 100, sequence % 100),
                "misafir" + sequence + "@example.com", 1 + random.nextInt(room.getType().getCapacity()),
                checkIn, checkOut, room.getType().getNightlyRate(), status, createdAt);
        if (status == ReservationStatus.CHECKED_OUT) {
            PaymentMethod[] methods = PaymentMethod.values();
            reservation.markCheckedOut(checkOut, methods[random.nextInt(methods.length)]);
        }
        return reservation;
    }
}

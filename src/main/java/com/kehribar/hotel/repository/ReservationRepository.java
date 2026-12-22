package com.kehribar.hotel.repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.kehribar.hotel.domain.Reservation;
import com.kehribar.hotel.domain.ReservationStatus;

public interface ReservationRepository extends JpaRepository<Reservation, Long> {

    boolean existsByCode(String code);

    long countByStatusAndCheckInBetween(ReservationStatus status, LocalDate first, LocalDate last);

    @Query("""
            select r from Reservation r
            join fetch r.room room join fetch room.type
            where r.status in (com.kehribar.hotel.domain.ReservationStatus.CONFIRMED,
                               com.kehribar.hotel.domain.ReservationStatus.CHECKED_IN)
            order by r.checkIn, room.number
            """)
    List<Reservation> findActive();

    /** Everything that may contain a night in [start, end), cancelled bookings excluded. */
    @Query("""
            select r from Reservation r
            join fetch r.room room join fetch room.type
            where r.status <> com.kehribar.hotel.domain.ReservationStatus.CANCELLED
              and r.checkIn < :end
              and (r.checkOut > :start
                   or r.status = com.kehribar.hotel.domain.ReservationStatus.CHECKED_IN)
            """)
    List<Reservation> findForPeriod(@Param("start") LocalDate start, @Param("end") LocalDate end);

    @Query("""
            select r from Reservation r
            join fetch r.room room join fetch room.type
            order by r.createdAt desc, r.id desc
            """)
    List<Reservation> findLatest(Pageable pageable);

    @Query("select r.room.type.id from Reservation r where r.id = :id")
    Optional<Long> findTypeIdByReservationId(@Param("id") Long id);

    @Query("select min(r.checkIn) from Reservation r")
    Optional<LocalDate> findFirstCheckIn();
}

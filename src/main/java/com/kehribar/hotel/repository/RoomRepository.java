package com.kehribar.hotel.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.kehribar.hotel.domain.Room;

public interface RoomRepository extends JpaRepository<Room, Long> {

    @Query("select r from Room r join fetch r.type order by r.number")
    List<Room> findAllWithType();

    @Query("select r from Room r join fetch r.type where r.type.id = :typeId order by r.number")
    List<Room> findByTypeId(@Param("typeId") Long typeId);

    @Query("select r from Room r join fetch r.type where r.number = :number")
    Optional<Room> findByNumber(@Param("number") int number);

    @Query("select r.type.id from Room r where r.number = :number")
    Optional<Long> findTypeIdByNumber(@Param("number") int number);
}

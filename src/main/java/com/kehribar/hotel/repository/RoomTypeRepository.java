package com.kehribar.hotel.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.kehribar.hotel.domain.RoomType;

import jakarta.persistence.LockModeType;

public interface RoomTypeRepository extends JpaRepository<RoomType, Long> {

    List<RoomType> findAllByOrderByNightlyRateAsc();

    /** Locks the category row so two people cannot take the last room at the same moment. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from RoomType t where t.id = :id")
    Optional<RoomType> findByIdForUpdate(@Param("id") Long id);
}

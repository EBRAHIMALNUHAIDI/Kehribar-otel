package com.kehribar.hotel.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/** A physical room with a door number. */
@Entity
@Table(name = "rooms")
public class Room {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "room_number", nullable = false, unique = true)
    private int number;

    @Column(name = "floor_number", nullable = false)
    private int floor;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "room_type_id", nullable = false)
    private RoomType type;

    protected Room() {
    }

    public Room(int number, int floor, RoomType type) {
        this.number = number;
        this.floor = floor;
        this.type = type;
    }

    public Long getId() {
        return id;
    }

    public int getNumber() {
        return number;
    }

    public int getFloor() {
        return floor;
    }

    public RoomType getType() {
        return type;
    }
}

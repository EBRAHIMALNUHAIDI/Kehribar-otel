package com.kehribar.hotel.domain;

import java.math.BigDecimal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** A room category, for example "Deluxe Oda". */
@Entity
@Table(name = "room_types")
public class RoomType {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 60)
    private String name;

    @Column(nullable = false, length = 600)
    private String description;

    /** Features separated by a vertical bar. */
    @Column(nullable = false, length = 400)
    private String features;

    @Column(name = "nightly_rate", nullable = false, precision = 12, scale = 2)
    private BigDecimal nightlyRate;

    @Column(nullable = false)
    private int capacity;

    @Column(name = "size_sqm", nullable = false)
    private int sizeSqm;

    /** File name inside src/main/resources/static/assets/images/ */
    @Column(name = "image_file", nullable = false, length = 80)
    private String imageFile;

    protected RoomType() {
    }

    public RoomType(String name, String description, String features, BigDecimal nightlyRate,
                    int capacity, int sizeSqm, String imageFile) {
        this.name = name;
        this.description = description;
        this.features = features;
        this.nightlyRate = nightlyRate;
        this.capacity = capacity;
        this.sizeSqm = sizeSqm;
        this.imageFile = imageFile;
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getDescription() {
        return description;
    }

    public String getFeatures() {
        return features;
    }

    public BigDecimal getNightlyRate() {
        return nightlyRate;
    }

    public int getCapacity() {
        return capacity;
    }

    public int getSizeSqm() {
        return sizeSqm;
    }

    public String getImageFile() {
        return imageFile;
    }
}

package com.kehribar.hotel.config;

import java.time.Clock;
import java.time.ZoneId;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** The hotel day always follows Turkish time, whatever the computer is set to. */
@Configuration
public class ClockConfig {

    @Bean
    public Clock hotelClock() {
        return Clock.system(ZoneId.of("Europe/Istanbul"));
    }
}

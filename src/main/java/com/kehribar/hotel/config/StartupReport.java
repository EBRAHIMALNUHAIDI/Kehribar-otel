package com.kehribar.hotel.config;

import java.util.ArrayList;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.core.env.Environment;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import com.kehribar.hotel.domain.RoomType;
import com.kehribar.hotel.repository.RoomTypeRepository;

/** Checks that every image exists on the classpath and prints the result to the console. */
@Component
public class StartupReport {

    private static final Logger log = LoggerFactory.getLogger(StartupReport.class);
    private static final String IMAGE_FOLDER = "static/assets/images/";

    private final RoomTypeRepository roomTypes;
    private final Environment environment;

    public StartupReport(RoomTypeRepository roomTypes, Environment environment) {
        this.roomTypes = roomTypes;
        this.environment = environment;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void report() {
        List<String> files = new ArrayList<>(List.of("otel-gece.jpg", "yedek-gorsel.jpg"));
        for (RoomType type : roomTypes.findAll()) {
            files.add(type.getImageFile());
        }
        List<String> missing = files.stream()
                .filter(file -> !new ClassPathResource(IMAGE_FOLDER + file).exists())
                .toList();

        if (missing.isEmpty()) {
            log.info("Görsel kontrolü: {} dosyanın tamamı bulundu.", files.size());
        } else {
            log.warn("Eksik görseller: {}. Dosyaları src/main/resources/{} klasörüne kopyalayın.",
                    missing, IMAGE_FOLDER);
        }
        String port = environment.getProperty("local.server.port", "8080");
        log.info("Uygulama hazır: http://localhost:{}/", port);
    }
}

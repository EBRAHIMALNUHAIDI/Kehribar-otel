package com.kehribar.hotel.controller;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import com.kehribar.hotel.service.ReservationService;

/** Serves the three pages. */
@Controller
public class PageController {

    private final ReservationService service;

    public PageController(ReservationService service) {
        this.service = service;
    }

    @GetMapping({"/", "/rezervasyon"})
    public String booking(Model model) {
        model.addAttribute("types", service.listRoomTypes());
        model.addAttribute("today", service.today().toString());
        model.addAttribute("page", "rezervasyon");
        return "rezervasyon";
    }

    @GetMapping("/resepsiyon")
    public String reception(Model model) {
        model.addAttribute("page", "resepsiyon");
        return "resepsiyon";
    }

    @GetMapping("/yonetici")
    public String dashboard(Model model) {
        model.addAttribute("page", "yonetici");
        return "yonetici";
    }
}

package com.ts3stats.web;

import com.ts3stats.service.StatsService;
import com.ts3stats.service.Ts3BotService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
@RequestMapping("/admin")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AdminController {

    private final Ts3BotService botService;
    private final StatsService statsService;

    @GetMapping
    public String adminPage(Model model) {
        model.addAttribute("botConnected", botService.isConnected());
        model.addAttribute("users", statsService.getAllUsersSummary());
        return "admin";
    }

    @PostMapping("/reconnect")
    public String reconnect() {
        botService.reconnect();
        return "redirect:/admin?reconnected";
    }

    @PostMapping("/action")
    public String action(@RequestParam String type, @RequestParam String message) {
        switch (type) {
            case "poke" -> botService.pokeAll(message);
            case "broadcast" -> botService.broadcast(message);
            case "modal" -> botService.sendModal(message);
        }
        return "redirect:/admin?success";
    }

    @PostMapping("/delete-stats")
    public String deleteStats(@RequestParam String uuid, @RequestParam String duration) {
        statsService.deleteStats(uuid, duration);
        return "redirect:/admin?deleted";
    }
}
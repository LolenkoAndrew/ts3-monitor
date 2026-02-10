package com.ts3stats.web;

import com.ts3stats.service.AchievementService;
import com.ts3stats.service.StatsService;
import com.ts3stats.service.Ts3BotService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;

import java.util.List;
import java.util.Map;

@Controller
@RequiredArgsConstructor
public class MainController {

    private final Ts3BotService botService;
    private final StatsService statsService;
    private final AchievementService achievementService;

    @Value("${app.clock.zone:Europe/Kiev}")
    private String clockZone;

    @Value("${app.clock.enabled:true}")
    private boolean clockEnabled;

    @GetMapping("/")
    public String index(Model model) {
        boolean isConnected = botService.isConnected();
        model.addAttribute("botConnected", isConnected);

        // Pass clock config to view
        model.addAttribute("clockZone", clockZone);
        model.addAttribute("clockEnabled", clockEnabled);

        if (isConnected) {
            model.addAttribute("onlineUsers", botService.getOnlineUsersDisplay());
        } else {
            model.addAttribute("onlineUsers", List.of());
        }

        model.addAttribute("leaderboard", statsService.getLeaderboard());
        model.addAttribute("history", statsService.getRecentHistory());
        model.addAttribute("allUsersList", statsService.getAllUsersSummary());
        model.addAttribute("dayCounts", statsService.getDayCounts30Days());
        model.addAttribute("activity24h", statsService.get24hActivity());
        return "index";
    }

    @GetMapping("/users")
    public String users(Model model) {
        model.addAttribute("users", statsService.getAllUsersSummary());
        return "users";
    }

    @GetMapping("/profile")
    public String profile(@RequestParam String uuid, Model model) {
        var stats = statsService.getUserProfile(uuid);
        if (stats == null) return "redirect:/";

        model.addAttribute("stats", stats);
        model.addAttribute("badges", achievementService.calculateAchievements(stats));
        model.addAttribute("history", statsService.getUserHistory(uuid));
        model.addAttribute("topChannels", statsService.getUserTopChannels(uuid));
        model.addAttribute("friends", statsService.getUserFriends(uuid));
        model.addAttribute("hourlyActivity", statsService.getUserHourlyActivity(uuid));
        
        return "profile";
    }

    @GetMapping("/timemachine")
    public String timeMachine(@RequestParam(required = false) String date, Model model) {
        if (date == null) {
            // Default to today if no date provided
            return "timemachine";
        }
        model.addAttribute("selectedDate", date);
        model.addAttribute("sessions", statsService.getSessionsByDate(date));
        return "timemachine";
    }

    @GetMapping("/login")
    public String login() {
        return "login";
    }

    @PostMapping("/api/predict")
    @ResponseBody
    public Map<String, Object> predictOnline(@RequestBody PredictRequest request) {
        return statsService.getOraclePredictions(request.uuids, request.day);
    }

    public record PredictRequest(List<String> uuids, int day) {
    }
}
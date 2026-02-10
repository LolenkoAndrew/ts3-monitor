package com.ts3stats.service;

import com.ts3stats.model.Achievement;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Service
public class AchievementService {

    public List<Achievement> calculateAchievements(Map<String, Object> stats) {
        List<Achievement> badges = new ArrayList<>();

        if (stats == null) return badges;

        long totalSeconds = ((Number) stats.get("total_sec")).longValue();
        long sessions = ((Number) stats.get("sessions")).longValue();
        long hours = totalSeconds / 3600;
        int weekend = (int) stats.get("weekend_sessions");

        // Hours based badges
        if (hours >= 1000) {
            badges.add(new Achievement("badge.immortal.name", "badge.immortal.desc", "bi-infinity"));
        } else if (hours >= 500) {
            badges.add(new Achievement("badge.maniac.name", "badge.maniac.desc", "bi-fire"));
        } else if (hours >= 100) {
            badges.add(new Achievement("badge.legend.name", "badge.legend.desc", "bi-trophy-fill"));
        } else if (hours >= 50) {
            badges.add(new Achievement("badge.resident.name", "badge.resident.desc", "bi-house-heart-fill"));
        } else if (hours >= 10) {
            badges.add(new Achievement("badge.newbie.name", "badge.newbie.desc", "bi-egg-fill"));
        }

        // Session count badges
        if (sessions >= 1000) {
            badges.add(new Achievement("badge.mp.name", "badge.mp.desc", "bi-bank"));
        } else if (sessions >= 100) {
            badges.add(new Achievement("badge.frequenter.name", "badge.frequenter.desc", "bi-door-open-fill"));
        } else if (sessions >= 20) {
            badges.add(new Achievement("badge.regular.name", "badge.regular.desc", "bi-person-check-fill"));
        }

        // Special
        if (weekend > 10) {
            badges.add(new Achievement("badge.weekend.name", "badge.weekend.desc", "bi-calendar-week-fill"));
        }

        return badges;
    }
}
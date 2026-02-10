package com.ts3stats.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class StatsService {

    private final JdbcTemplate jdbcTemplate;

    @Transactional
    public void saveSession(String uuid, String nickname, String channel, String country, LocalDateTime startTime) {
        var endTime = LocalDateTime.now(ZoneOffset.UTC);
        long duration = ChronoUnit.SECONDS.between(startTime, endTime);

        if (duration < 5) return;

        var cleanedNick = sanitizeNickname(nickname);

        try {
            var lastSession = jdbcTemplate.queryForMap("SELECT * FROM user_sessions WHERE client_uuid = ? ORDER BY id DESC LIMIT 1", uuid);

            String dbEndTime = (String) lastSession.get("end_time");
            String dbChannel = (String) lastSession.get("last_channel");
            int id = (int) lastSession.get("id");

            if (dbEndTime != null && dbChannel != null && dbChannel.equals(channel)) {
                var lastEnd = LocalDateTime.parse(dbEndTime);
                long gap = ChronoUnit.SECONDS.between(lastEnd, startTime);

                if (gap < 300 && gap >= -60) {
                    var originalStart = LocalDateTime.parse((String) lastSession.get("start_time"));
                    long totalDuration = ChronoUnit.SECONDS.between(originalStart, endTime);

                    jdbcTemplate.update("UPDATE user_sessions SET end_time = ?, nickname = ?, duration_seconds = ? WHERE id = ?", endTime.toString(), cleanedNick, totalDuration, id);
                    return;
                }
            }
        } catch (EmptyResultDataAccessException ignored) {
        }

        jdbcTemplate.update("""
                INSERT INTO user_sessions (client_uuid, nickname, start_time, end_time, duration_seconds, last_channel, country_code) 
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """, uuid, cleanedNick, startTime.toString(), endTime.toString(), duration, channel, country);
    }

    public Map<String, Object> getUserProfile(String uuid) {
        try {
            var stats = jdbcTemplate.queryForMap("""
                    SELECT nickname, 
                           COUNT(*) as sessions, 
                           SUM(duration_seconds) as total_sec, 
                           CAST(AVG(duration_seconds) AS INTEGER) as avg_sec, -- ROUNDED HERE
                           MIN(start_time) as first_seen, 
                           MAX(start_time) as last_seen, 
                           MAX(duration_seconds) as max_session 
                    FROM user_sessions WHERE client_uuid = ?
                    """, uuid);

            Number sessions = (Number) stats.get("sessions");
            if (sessions == null || sessions.intValue() == 0 || stats.get("nickname") == null) {
                return null;
            }

            int weekendSessions = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM user_sessions WHERE client_uuid = ? AND strftime('%w', start_time) IN ('0','6')", Integer.class, uuid);
            stats.put("weekend_sessions", weekendSessions);

            return stats;
        } catch (EmptyResultDataAccessException e) {
            return null;
        }
    }

    public List<Map<String, Object>> getChannelStats() {
        return jdbcTemplate.queryForList("""
                    SELECT last_channel, 
                           COUNT(*) as visits, 
                           SUM(duration_seconds) as total_seconds, 
                           CAST(AVG(duration_seconds) AS INTEGER) as avg_seconds -- ROUNDED HERE
                    FROM user_sessions 
                    GROUP BY last_channel 
                    HAVING visits > 5 
                    ORDER BY total_seconds DESC
                """);
    }

    public List<Map<String, Object>> getLeaderboard() {
        return jdbcTemplate.queryForList("""
                SELECT nickname, client_uuid, SUM(duration_seconds) as total_seconds 
                FROM user_sessions GROUP BY client_uuid ORDER BY total_seconds DESC LIMIT 10
                """);
    }

    public List<Map<String, Object>> getRecentHistory() {
        List<Map<String, Object>> rawList = jdbcTemplate.queryForList("SELECT * FROM user_sessions ORDER BY id DESC LIMIT 20");

        return rawList.stream().map(row -> {
            String country = (String) row.get("country_code");
            row.put("country_flag", getCountryFlag(country));

            String startStr = (String) row.get("start_time");
            if (startStr != null) {
                try {
                    LocalDateTime dt = LocalDateTime.parse(startStr);
                    DateTimeFormatter fmt = DateTimeFormatter.ofPattern("dd.MM, HH:mm");
                    row.put("formatted_date", dt.format(fmt));
                } catch (Exception e) {
                    row.put("formatted_date", startStr);
                }
            }

            // 3. Duration (Hours and Minutes)
            long sec = ((Number) row.get("duration_seconds")).longValue();
            row.put("duration_h", sec / 3600);
            row.put("duration_m", (sec % 3600) / 60);

            return row;
        }).toList();
    }

    private String getCountryFlag(String code) {
        if (code == null || code.length() != 2) return "❓";
        if (code.equalsIgnoreCase("Unknown")) return "❓";

        code = code.toUpperCase();
        int firstLetter = Character.codePointAt(code, 0) - 0x41 + 0x1F1E6;
        int secondLetter = Character.codePointAt(code, 1) - 0x41 + 0x1F1E6;
        return new String(Character.toChars(firstLetter)) + new String(Character.toChars(secondLetter));
    }

    public List<Map<String, Object>> getAllUsersSummary() {
        return jdbcTemplate.queryForList("""
                    SELECT client_uuid, nickname, 
                           SUM(duration_seconds) as total_seconds, 
                           COUNT(id) as sessions_count, 
                           MAX(start_time) as last_seen 
                    FROM user_sessions 
                    GROUP BY client_uuid 
                    ORDER BY total_seconds DESC
                """);
    }

    public List<Map<String, Object>> getUserHistory(String uuid) {
        return jdbcTemplate.queryForList("SELECT * FROM user_sessions WHERE client_uuid = ? ORDER BY start_time DESC LIMIT 50", uuid);
    }

    public List<Map<String, Object>> getSessionsByDate(String dateStr) {
        if (dateStr == null || dateStr.isBlank()) return List.of();
        return jdbcTemplate.queryForList("SELECT * FROM user_sessions WHERE start_time LIKE ? ORDER BY start_time DESC", dateStr + "%");
    }

    @Transactional
    public void deleteStats(String uuid, String durationType) {
        LocalDateTime threshold = LocalDateTime.now(ZoneOffset.UTC);

        switch (durationType) {
            case "30m" -> threshold = threshold.minusMinutes(30);
            case "1h" -> threshold = threshold.minusHours(1);
            case "6h" -> threshold = threshold.minusHours(6);
            case "12h" -> threshold = threshold.minusHours(12);
            case "24h" -> threshold = threshold.minusHours(24);
            case "3d" -> threshold = threshold.minusDays(3);
            case "30d" -> threshold = threshold.minusDays(30);
            case "all" -> {
                jdbcTemplate.update("DELETE FROM user_sessions WHERE client_uuid = ?", uuid);
                return;
            }
        }

        jdbcTemplate.update("DELETE FROM user_sessions WHERE client_uuid = ? AND start_time >= ?", uuid, threshold.toString());
    }

    public Map<String, Object> getGraphData() {
        var nodes = jdbcTemplate.queryForList("""
                    SELECT client_uuid as id, nickname as label, SUM(duration_seconds) as value 
                    FROM user_sessions 
                    WHERE start_time > datetime('now', '-365 days') 
                    GROUP BY client_uuid HAVING value > 3600
                """);

        var edges = jdbcTemplate.queryForList("""
                    SELECT t1.client_uuid as from_id, t2.client_uuid as to_id, COUNT(*) as value 
                    FROM user_sessions t1 
                    JOIN user_sessions t2 ON t1.last_channel = t2.last_channel 
                    WHERE t1.client_uuid < t2.client_uuid 
                      AND t1.start_time > datetime('now', '-365 days') 
                      AND abs(strftime('%s', t1.start_time) - strftime('%s', t2.start_time)) < 1800 
                    GROUP BY t1.client_uuid, t2.client_uuid 
                    HAVING value >= 5
                """);

        return Map.of("nodes", nodes, "edges", edges);
    }

    public Map<String, Object> getVersusStats(String uuid1, String uuid2) {
        var u1 = getUserProfile(uuid1);
        var u2 = getUserProfile(uuid2);

        Long overlap = jdbcTemplate.queryForObject("""
                    SELECT SUM(MIN(t1.duration_seconds, t2.duration_seconds)) 
                    FROM user_sessions t1 
                    JOIN user_sessions t2 ON t1.last_channel = t2.last_channel 
                    WHERE t1.client_uuid = ? AND t2.client_uuid = ? 
                      AND t1.end_time > t2.start_time AND t1.start_time < t2.end_time
                """, Long.class, uuid1, uuid2);

        return Map.of("u1", u1, "u2", u2, "overlap", overlap != null ? overlap : 0L);
    }

    public List<List<Object>> getGeoData() {
        var data = new java.util.ArrayList<List<Object>>();
        data.add(List.of("Country", "Users"));

        jdbcTemplate.query("""
                    SELECT country_code, COUNT(DISTINCT client_uuid) as count 
                    FROM user_sessions 
                    WHERE country_code IS NOT NULL AND country_code != 'Unknown' 
                    GROUP BY country_code
                """, rs -> {
            data.add(List.of(rs.getString("country_code"), rs.getInt("count")));
        });
        return data;
    }

    public int[][] getHeatmapData() {
        int[][] data = new int[7][24];
        var sessions = jdbcTemplate.queryForList("SELECT start_time, end_time FROM user_sessions WHERE start_time > datetime('now', '-30 days')");

        for (var s : sessions) {
            try {
                LocalDateTime start = LocalDateTime.parse((String) s.get("start_time"));
                LocalDateTime end = LocalDateTime.parse((String) s.get("end_time"));

                while (start.isBefore(end)) {
                    int day = start.getDayOfWeek().getValue() - 1;
                    int hour = start.getHour();
                    data[day][hour]++;
                    start = start.plusHours(1);
                }
            } catch (Exception ignored) {
            }
        }
        return data;
    }

    public Map<String, Object> getOraclePredictions(List<String> uuids, int targetDayIso) {
        // targetDayIso: 1 (Mon) to 7 (Sun)

        var now = LocalDateTime.now(ZoneOffset.UTC);
        var sixMonthsAgo = now.minusMonths(6);

        // 1. Fetch all sessions for these users in the last 6 months
        // We use "IN" clause for UUIDs.
        // Note: Creating dynamic IN clause with JdbcTemplate requires care,
        // but for simplicity with a few users, we can loop or use a named parameter template.
        // Here is a loop-based approach which is safe and simple for small lists.

        Map<String, List<Map<String, Object>>> userSessions = new java.util.HashMap<>();

        for (String uuid : uuids) {
            var sessions = jdbcTemplate.queryForList("SELECT start_time, end_time FROM user_sessions WHERE client_uuid = ? AND (end_time IS NULL OR end_time >= ?)", uuid, sixMonthsAgo.toString());
            userSessions.put(uuid, sessions);
        }

        int[] hourlyChances = new int[24];
        int weeksAnalyzed = 0;

        // 2. Iterate 24 hours of the day
        for (int hour = 0; hour < 24; hour++) {
            int hitCount = 0;
            int sampleCount = 0;

            // Look back 26 weeks (approx 6 months)
            for (int w = 0; w < 26; w++) {
                // Calculate the specific date/time for this weekday 'w' weeks ago
                LocalDateTime checkTime = now.minusWeeks(w).with(DayOfWeek.of(targetDayIso)).withHour(hour).withMinute(30) // Check half-hour mark
                        .withSecond(0);

                if (checkTime.isAfter(now)) continue; // Don't check future
                if (checkTime.isBefore(sixMonthsAgo)) break; // Stop at limit

                sampleCount++;

                // Check if ALL users were online at this specific moment
                boolean allOnline = true;
                for (String uuid : uuids) {
                    boolean userOnline = false;
                    List<Map<String, Object>> sessions = userSessions.get(uuid);

                    if (sessions != null) {
                        for (Map<String, Object> s : sessions) {
                            LocalDateTime start = LocalDateTime.parse((String) s.get("start_time"));
                            String endStr = (String) s.get("end_time");
                            LocalDateTime end = (endStr != null) ? LocalDateTime.parse(endStr) : now;

                            // Check if time falls within session
                            if (!checkTime.isBefore(start) && !checkTime.isAfter(end)) {
                                userOnline = true;
                                break;
                            }
                        }
                    }
                    if (!userOnline) {
                        allOnline = false;
                        break;
                    }
                }

                if (allOnline) hitCount++;
            }

            if (sampleCount > 0) {
                hourlyChances[hour] = (int) (((double) hitCount / sampleCount) * 100.0);
            }
            weeksAnalyzed = Math.max(weeksAnalyzed, sampleCount);
        }

        return Map.of("data", hourlyChances, "weeksAnalyzed", weeksAnalyzed);
    }

    public Map<String, Object> get24hActivity() {
        int[] data = new int[24];
        String[] labels = new String[24];

        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);

        var sessions = jdbcTemplate.queryForList("SELECT start_time, end_time FROM user_sessions WHERE start_time <= ? AND (end_time >= ? OR end_time IS NULL)", now.toString(), now.minusHours(24).toString());

        for (int i = 0; i < 24; i++) {
            LocalDateTime hourStart = now.minusHours(23 - i).withMinute(0).withSecond(0);
            LocalDateTime hourEnd = hourStart.plusHours(1);

            labels[i] = String.format("%02d:00", hourStart.getHour());

            int count = 0;
            for (var s : sessions) {
                try {
                    LocalDateTime sStart = LocalDateTime.parse((String) s.get("start_time"));
                    String endStr = (String) s.get("end_time");
                    LocalDateTime sEnd = (endStr == null) ? now : LocalDateTime.parse(endStr);

                    // Check if session overlaps with this hour window
                    if (sStart.isBefore(hourEnd) && sEnd.isAfter(hourStart)) {
                        count++;
                    }
                } catch (Exception ignored) {
                }
            }
            data[i] = count;
        }

        return Map.of("data", data, "labels", labels);
    }

    public int[] getDayCounts30Days() {
        int[] dayCounts = new int[7];
        List<String> dates = jdbcTemplate.queryForList("SELECT start_time FROM user_sessions WHERE start_time > datetime('now', '-30 days')", String.class);

        for (String d : dates) {
            try {
                int dayIdx = LocalDateTime.parse(d).getDayOfWeek().getValue() - 1;
                dayCounts[dayIdx]++;
            } catch (Exception ignored) {
            }
        }
        return dayCounts;
    }

    public List<Map<String, Object>> getUserTopChannels(String uuid) {
        return jdbcTemplate.queryForList("""
                    SELECT last_channel, SUM(duration_seconds) as total_seconds 
                    FROM user_sessions 
                    WHERE client_uuid = ? 
                    GROUP BY last_channel 
                    ORDER BY total_seconds DESC 
                    LIMIT 5
                """, uuid);
    }

    public List<Map<String, Object>> getUserFriends(String uuid) {
        return jdbcTemplate.queryForList("""
                    SELECT t2.client_uuid, t2.nickname, 
                           SUM(MAX(0, MIN(strftime('%s', t1.end_time), strftime('%s', t2.end_time)) - MAX(strftime('%s', t1.start_time), strftime('%s', t2.start_time)))) as overlap_sec
                    FROM user_sessions t1
                    JOIN user_sessions t2 ON t1.last_channel = t2.last_channel
                    WHERE t1.client_uuid = ? 
                      AND t2.client_uuid != ?
                      AND t1.end_time > t2.start_time 
                      AND t1.start_time < t2.end_time
                    GROUP BY t2.client_uuid
                    ORDER BY overlap_sec DESC
                    LIMIT 5
                """, uuid, uuid);
    }

    public int[] getUserHourlyActivity(String uuid) {
        int[] hours = new int[24];

        // Fetch all sessions for this user
        var sessions = jdbcTemplate.queryForList(
                "SELECT start_time, end_time FROM user_sessions WHERE client_uuid = ?",
                uuid
        );

        for (var s : sessions) {
            try {
                LocalDateTime start = LocalDateTime.parse((String) s.get("start_time"));
                String endStr = (String) s.get("end_time");
                // If currently online, assume 'now'
                LocalDateTime end = (endStr == null) ? LocalDateTime.now(ZoneOffset.UTC) : LocalDateTime.parse(endStr);

                // Avoid infinite loops for bad data
                if (start.isAfter(end)) continue;

                // Simple approach: Increment the hour for every hour the session touches
                // We clone 'curr' to not modify 'start'
                LocalDateTime curr = start.withMinute(0).withSecond(0).withNano(0);

                while (curr.isBefore(end) || (curr.getHour() == end.getHour() && curr.getDayOfYear() == end.getDayOfYear())) {
                    hours[curr.getHour()]++;
                    curr = curr.plusHours(1);

                    // Safety break for extremely long sessions (ghost connections) > 24h
                    if (java.time.Duration.between(start, curr).toHours() > 24) break;
                }
            } catch (Exception ignored) {
            }
        }
        return hours;
    }

    private String sanitizeNickname(String original) {
        if (original == null) return "Unknown";
        var cleaned = original.replaceAll("\\d+$", "");
        return cleaned.isBlank() ? original : cleaned;
    }
}
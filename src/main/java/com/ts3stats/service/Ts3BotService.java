package com.ts3stats.service;

import com.github.theholywaffle.teamspeak3.TS3Api;
import com.github.theholywaffle.teamspeak3.TS3Config;
import com.github.theholywaffle.teamspeak3.TS3Query;
import com.github.theholywaffle.teamspeak3.api.event.ClientJoinEvent;
import com.github.theholywaffle.teamspeak3.api.event.ClientLeaveEvent;
import com.github.theholywaffle.teamspeak3.api.event.ClientMovedEvent;
import com.github.theholywaffle.teamspeak3.api.event.TS3EventAdapter;
import com.github.theholywaffle.teamspeak3.api.reconnect.ReconnectStrategy;
import com.github.theholywaffle.teamspeak3.api.wrapper.Client;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executor;

@Slf4j
@Service
@RequiredArgsConstructor
public class Ts3BotService {

    private final StatsService statsService;
    private final Executor botExecutor;

    private final Map<Integer, ClientSession> onlineUsers = new ConcurrentHashMap<>();
    private final Map<Integer, String> channelCache = new ConcurrentHashMap<>();

    private TS3Query query;
    private TS3Api api;
    private volatile boolean running = true;

    @Value("${ts3.host}")
    private String host;
    @Value("${ts3.username}")
    private String username;
    @Value("${ts3.password}")
    private String password;
    @Value("${ts3.nickname}")
    private String botNickname;

    @PostConstruct
    public void start() {
        botExecutor.execute(this::connectionLoop);
    }

    private void connectionLoop() {
        while (running) {
            try {
                if (query == null || !query.isConnected()) {
                    connect();
                }
                Thread.sleep(5000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            } catch (Exception e) {
                log.error("TS3 Connection Error", e);
                try {
                    Thread.sleep(10000);
                } catch (InterruptedException ignored) {
                }
            }
        }
    }

    private synchronized void connect() {
        try {
            if (query != null) query.exit();

            var config = new TS3Config();
            config.setHost(host);
            config.setReconnectStrategy(ReconnectStrategy.exponentialBackoff());
            config.setEnableCommunicationsLogging(false);

            query = new TS3Query(config);
            query.connect();

            api = query.getApi();
            api.login(username, password);
            api.selectVirtualServerById(1);
            api.setNickname(botNickname);

            registerEvents();
            refreshOnlineUsers();

            log.info("Connected to TeamSpeak as {}", botNickname);
        } catch (Exception e) {
            log.error("Failed to connect: {}", e.getMessage());
            query = null;
        }
    }

    private void registerEvents() {
        api.registerAllEvents();
        api.addTS3Listeners(new TS3EventAdapter() {
            @Override
            public void onClientJoin(ClientJoinEvent e) {
                var info = api.getClientInfo(e.getClientId());
                handleJoin(e.getClientId(), e.getUniqueClientIdentifier(), e.getClientNickname(), info.getChannelId(), info.getCountry());
            }

            @Override
            public void onClientLeave(ClientLeaveEvent e) {
                handleLeave(e.getClientId());
            }

            @Override
            public void onClientMoved(ClientMovedEvent e) {
                handleMove(e.getClientId(), e.getTargetChannelId());
            }
        });
    }

    private void refreshOnlineUsers() {
        onlineUsers.clear();
        api.getChannels().forEach(c -> channelCache.put(c.getId(), c.getName()));

        for (Client c : api.getClients()) {
            if (!c.isServerQueryClient()) {
                handleJoin(c.getId(), c.getUniqueIdentifier(), c.getNickname(), c.getChannelId(), c.getCountry());
            }
        }
    }

    public boolean isConnected() {
        return query != null && query.isConnected();
    }

    public void reconnect() {
        if (query != null) query.exit();
        query = null;
    }

    public void pokeAll(String message) {
        if (api == null) return;
        api.getClients().stream().filter(c -> !c.isServerQueryClient()).forEach(c -> api.pokeClient(c.getId(), message));
    }

    public void broadcast(String message) {
        if (api != null) api.sendServerMessage(message);
    }

    public void sendModal(String message) {
        if (api == null) return;
        api.getClients().stream().filter(c -> !c.isServerQueryClient()).forEach(c -> {
            try {
                api.sendPrivateMessage(c.getId(), "[INFO]: " + message);
            } catch (Exception e) {
                log.warn("Failed to send modal to client {}: {}", c.getNickname(), e.getMessage());
            }
        });
    }

    public List<Map<String, String>> getOnlineUsersDisplay() {
        var list = new ArrayList<Map<String, String>>();
        var now = LocalDateTime.now(ZoneOffset.UTC);

        onlineUsers.values().forEach(user -> {
            var duration = java.time.Duration.between(user.startTime(), now);
            list.add(Map.of("nickname", user.nickname(), "channel", user.channel(), "loginTime", String.format("%02d:%02d", duration.toHours(), duration.toMinutesPart())));
        });

        list.sort(Comparator.comparing(m -> m.get("nickname")));
        return list;
    }

    private void handleJoin(int id, String uuid, String nick, int channelId, String country) {
        if (nick.startsWith("ServerQuery") || nick.equals(botNickname)) return;

        var channelName = channelCache.getOrDefault(channelId, "Unknown");
        var safeCountry = (country == null || country.isEmpty()) ? "Unknown" : country;

        onlineUsers.put(id, new ClientSession(uuid, nick, channelName, safeCountry, LocalDateTime.now(ZoneOffset.UTC)));
    }

    private void handleLeave(int id) {
        var session = onlineUsers.remove(id);
        if (session != null) {
            statsService.saveSession(session.uuid(), session.nickname(), session.channel(), session.country(), session.startTime());
        }
    }

    private void handleMove(int id, int newChannelId) {
        var session = onlineUsers.get(id);
        if (session != null) {
            handleLeave(id);
            var newChannel = channelCache.getOrDefault(newChannelId, "Unknown");
            onlineUsers.put(id, new ClientSession(session.uuid(), session.nickname(), newChannel, session.country(), LocalDateTime.now(ZoneOffset.UTC)));
        }
    }

    @PreDestroy
    public void shutdown() {
        running = false;
        onlineUsers.keySet().forEach(this::handleLeave);
        if (query != null) query.exit();
    }

    public record ClientSession(String uuid, String nickname, String channel, String country, LocalDateTime startTime) {
    }
}
package com.typeverse.websocket;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;

import java.io.IOException;
import java.util.Collections;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArraySet;

@Component
public class WebSocketSessionRegistry {

    private static final Logger log = LoggerFactory.getLogger(WebSocketSessionRegistry.class);

    public record SessionMeta(String roomCode, String playerId) {}

    // roomCode (uppercase) -> set of active browser WebSocket sessions
    private final Map<String, Set<WebSocketSession>> roomSessions = new ConcurrentHashMap<>();

    // sessionId -> SessionMeta (fast reverse lookup when a socket disconnects)
    private final Map<String, SessionMeta> sessionIndex = new ConcurrentHashMap<>();
    private final Map<String, Object> sessionLocks = new ConcurrentHashMap<>();

    public void register(String roomCode, String playerId, WebSocketSession session) {
        String codeUpper = roomCode.toUpperCase();
        roomSessions.computeIfAbsent(codeUpper, k -> new CopyOnWriteArraySet<>()).add(session);
        sessionIndex.put(session.getId(), new SessionMeta(codeUpper, playerId));
        sessionLocks.putIfAbsent(session.getId(), new Object());
        int total = roomSessions.get(codeUpper).size();
        log.info("WebSocket session registered: {} (Player: {}, Room: {}, Total Active Sessions in Room: {})",
                session.getId(), playerId, codeUpper, total);
    }

    public Optional<SessionMeta> unregister(WebSocketSession session) {
        sessionLocks.remove(session.getId());
        SessionMeta meta = sessionIndex.remove(session.getId());
        if (meta != null) {
            Set<WebSocketSession> sessions = roomSessions.get(meta.roomCode());
            int remaining = 0;
            if (sessions != null) {
                sessions.remove(session);
                remaining = sessions.size();
                if (sessions.isEmpty()) {
                    roomSessions.remove(meta.roomCode());
                }
            }
            log.info("WebSocket session unregistered: {} (Player: {}, Room: {}, Remaining Sessions in Room: {})",
                    session.getId(), meta.playerId(), meta.roomCode(), remaining);
            return Optional.of(meta);
        }
        return Optional.empty();
    }

    public Set<WebSocketSession> getSessionsForRoom(String roomCode) {
        if (roomCode == null) {
            return Collections.emptySet();
        }
        Set<WebSocketSession> sessions = roomSessions.get(roomCode.toUpperCase());
        return (sessions != null) ? Collections.unmodifiableSet(sessions) : Collections.emptySet();
    }

    public Optional<SessionMeta> getSessionMeta(String sessionId) {
        return Optional.ofNullable(sessionIndex.get(sessionId));
    }

    /**
     * Thread-safe WebSocket send synchronized per session to prevent Tomcat TEXT_PARTIAL_WRITING crashes.
     */
    public boolean sendSafe(WebSocketSession session, TextMessage message) {
        if (session == null || message == null || !session.isOpen()) {
            return false;
        }
        Object lock = sessionLocks.computeIfAbsent(session.getId(), id -> new Object());
        try {
            synchronized (lock) {
                if (!session.isOpen()) {
                    sessionLocks.remove(session.getId());
                    return false;
                }
                session.sendMessage(message);
                return true;
            }
        } catch (IllegalStateException | IOException e) {
            log.debug("Failed to deliver WebSocket message to session {}: {}", session.getId(), e.getMessage());
            return false;
        }
    }
}
package com.typeverse.websocket;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;

import java.io.IOException;
import java.util.Set;

@Service
public class RoomBroadcastService {

    private static final Logger log = LoggerFactory.getLogger(RoomBroadcastService.class);

    private final WebSocketSessionRegistry sessionRegistry;
    private final ObjectMapper objectMapper;

    public RoomBroadcastService(WebSocketSessionRegistry sessionRegistry, ObjectMapper objectMapper) {
        this.sessionRegistry = sessionRegistry;
        this.objectMapper = objectMapper;
    }

    /**
     * Broadcasts an event object as JSON to all connected participants in a room.
     */
    public void broadcastToRoom(String roomCode, Object payload) {
        if (roomCode == null || payload == null) {
            return;
        }

        String codeUpper = roomCode.toUpperCase().trim();
        Set<WebSocketSession> sessions = sessionRegistry.getSessionsForRoom(codeUpper);
        if (sessions.isEmpty()) {
            log.info("BROADCAST: No active WebSocket sessions found for room: {}", codeUpper);
            return;
        }

        try {
            String json = objectMapper.writeValueAsString(payload);
            TextMessage message = new TextMessage(json);
            log.info("BROADCAST: Delivering message to {} sessions in room {}", sessions.size(), codeUpper);

            for (WebSocketSession session : sessions) {
                if (session.isOpen()) {
                    try {
                        synchronized (session) {
                            session.sendMessage(message);
                        }
                    } catch (IOException e) {
                        log.warn("Failed to deliver WebSocket message to session {}: {}", session.getId(), e.getMessage());
                    }
                }
            }
        } catch (Exception e) {
            log.error("Failed to serialize or broadcast message to room {}: ", codeUpper, e);
        }
    }
}
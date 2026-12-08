package com.typeverse.websocket;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.typeverse.dto.TypingInputMessage;
import com.typeverse.entity.RoomStatus;
import com.typeverse.runtime.ActiveRoomState;
import com.typeverse.runtime.ActiveRoomStore;
import com.typeverse.security.GuestTokenService;
import com.typeverse.security.WebSocketHandshakeInterceptor;
import com.typeverse.service.RaceService;
import com.typeverse.service.RoomService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.io.IOException;
import java.util.Optional;

@Component
public class RaceWebSocketHandler extends TextWebSocketHandler {

    private static final Logger log = LoggerFactory.getLogger(RaceWebSocketHandler.class);

    private final WebSocketSessionRegistry sessionRegistry;
    private final ActiveRoomStore activeRoomStore;
    private final RaceService raceService;
    private final RoomService roomService;
    private final ObjectMapper objectMapper;
    private final GuestTokenService guestTokenService;

    public RaceWebSocketHandler(WebSocketSessionRegistry sessionRegistry,
                                ActiveRoomStore activeRoomStore,
                                RaceService raceService,
                                RoomService roomService,
                                ObjectMapper objectMapper) {
        this(sessionRegistry, activeRoomStore, raceService, roomService, objectMapper, null);
    }

    @Autowired
    public RaceWebSocketHandler(WebSocketSessionRegistry sessionRegistry,
                                ActiveRoomStore activeRoomStore,
                                RaceService raceService,
                                RoomService roomService,
                                ObjectMapper objectMapper,
                                @Autowired(required = false) GuestTokenService guestTokenService) {
        this.sessionRegistry = sessionRegistry;
        this.activeRoomStore = activeRoomStore;
        this.raceService = raceService;
        this.roomService = roomService;
        this.objectMapper = objectMapper;
        this.guestTokenService = guestTokenService;
    }

    @Override
    public void afterConnectionEstablished(WebSocketSession session) {
        String playerId = (String) session.getAttributes().get(WebSocketHandshakeInterceptor.ATTR_PLAYER_ID);
        String roomCode = (String) session.getAttributes().get(WebSocketHandshakeInterceptor.ATTR_ROOM_CODE);
        Long userId = (Long) session.getAttributes().get(WebSocketHandshakeInterceptor.ATTR_USER_ID);
        String displayName = (String) session.getAttributes().get(WebSocketHandshakeInterceptor.ATTR_DISPLAY_NAME);

        log.info("WebSocket connection established: Session {} (User: {}, Player: {}, Room: {})",
                session.getId(), displayName, playerId, roomCode);

        if (roomCode != null) {
            bindSessionToRoom(session, roomCode, playerId, userId);
        } else {
            try {
                session.sendMessage(new TextMessage("{\"event\":\"CONNECTED\",\"status\":\"OK\"}"));
            } catch (IOException ignored) {}
        }
    }

    public void bindSessionToRoom(WebSocketSession session, String roomCode, String playerId, Long userId) {
        if (roomCode == null || session == null) return;
        String codeUpper = roomCode.toUpperCase().trim();
        Optional<ActiveRoomState> roomOpt = activeRoomStore.getRoom(codeUpper);

        if (roomOpt.isEmpty() || roomOpt.get().isTerminated() || roomOpt.get().getStatus() == RoomStatus.CANCELLED) {
            log.warn("WebSocket attempting to bind to terminated or non-existent room {}. Closing session {}", codeUpper, session.getId());
            try {
                session.close(CloseStatus.POLICY_VIOLATION);
            } catch (IOException ignored) {}
            return;
        }

        ActiveRoomState activeRoom = roomOpt.get();
        String resolvedPlayerId = playerId;
        if ((resolvedPlayerId == null || resolvedPlayerId.isBlank()) && userId != null) {
            resolvedPlayerId = activeRoom.findPlayerIdByUserId(userId).orElse(null);
        }

        if (resolvedPlayerId != null && activeRoom.hasPlayer(resolvedPlayerId)) {
            session.getAttributes().put(WebSocketHandshakeInterceptor.ATTR_ROOM_CODE, codeUpper);
            session.getAttributes().put(WebSocketHandshakeInterceptor.ATTR_PLAYER_ID, resolvedPlayerId);

            roomService.cancelPlayerDisconnectGrace(codeUpper, resolvedPlayerId);
            sessionRegistry.register(codeUpper, resolvedPlayerId, session);
            activeRoom.bindSession(resolvedPlayerId, session.getId());

            log.info("WebSocket session {} bound to Player {} in Room {}", session.getId(), resolvedPlayerId, codeUpper);
            roomService.broadcastRoomState(codeUpper);
        } else {
            log.warn("Could not bind session {} to room {}: resolvedPlayerId was {}", session.getId(), codeUpper, resolvedPlayerId);
        }
    }

    @Override
    public void handleTextMessage(WebSocketSession session, TextMessage message) {
        String playerId = (String) session.getAttributes().get(WebSocketHandshakeInterceptor.ATTR_PLAYER_ID);
        String roomCode = (String) session.getAttributes().get(WebSocketHandshakeInterceptor.ATTR_ROOM_CODE);
        Long userId = (Long) session.getAttributes().get(WebSocketHandshakeInterceptor.ATTR_USER_ID);
        String payload = message.getPayload();

        try {
            JsonNode root = objectMapper.readTree(payload);
            String event = root.path("event").asText("");

            if ("SUBSCRIBE_ROOM".equalsIgnoreCase(event)) {
                String targetRoom = root.path("roomCode").asText("");
                String token = root.path("token").asText("");
                String reqPlayerId = root.path("playerId").asText("");
                handleSubscribeRoom(session, targetRoom, token, reqPlayerId, userId);
            } else if ("UNSUBSCRIBE_ROOM".equalsIgnoreCase(event)) {
                handleUnsubscribeRoom(session);
            } else if ("TYPING_INPUT".equalsIgnoreCase(event)) {
                if (playerId != null) {
                    TypingInputMessage typingInput = objectMapper.treeToValue(root, TypingInputMessage.class);
                    raceService.processTypingInput(playerId, typingInput);
                }
            } else if ("PING".equalsIgnoreCase(event)) {
                session.sendMessage(new TextMessage("{\"event\":\"PONG\"}"));
            } else if ("LEAVE_ROOM".equalsIgnoreCase(event)) {
                log.info("Player {} requested to leave room {} via WebSocket", playerId, roomCode);
                if (roomCode != null && playerId != null) {
                    roomService.leaveRoom(roomCode, playerId, userId);
                }
                handleUnsubscribeRoom(session);
            } else {
                log.debug("Unknown or unhandled WebSocket event: {}", event);
            }
        } catch (Exception e) {
            log.error("Error processing WebSocket message from player {} in session {}: ", playerId, session.getId(), e);
        }
    }

    private void handleSubscribeRoom(WebSocketSession session, String roomCode, String token, String reqPlayerId, Long userId) {
        if (roomCode == null || roomCode.isBlank()) return;
        String codeUpper = roomCode.toUpperCase().trim();

        Optional<ActiveRoomState> roomOpt = activeRoomStore.getRoom(codeUpper);
        if (roomOpt.isEmpty() || roomOpt.get().isTerminated() || roomOpt.get().getStatus() == RoomStatus.CANCELLED) {
            log.warn("Cannot subscribe session {} to dead/cancelled room {}", session.getId(), codeUpper);
            try {
                session.sendMessage(new TextMessage("{\"event\":\"ERROR\",\"message\":\"Room no longer exists\"}"));
            } catch (Exception ignored) {}
            return;
        }

        ActiveRoomState activeRoom = roomOpt.get();
        String resolvedPlayerId = (reqPlayerId != null && !reqPlayerId.isBlank()) ? reqPlayerId : null;

        if (resolvedPlayerId == null && token != null && !token.isBlank() && guestTokenService != null) {
            resolvedPlayerId = guestTokenService.validateToken(token)
                    .map(GuestTokenService.GuestPrincipal::playerId)
                    .orElse(null);
        }
        if (resolvedPlayerId == null && userId != null) {
            resolvedPlayerId = activeRoom.findPlayerIdByUserId(userId).orElse(null);
        }

        if (resolvedPlayerId != null && activeRoom.hasPlayer(resolvedPlayerId)) {
            session.getAttributes().put(WebSocketHandshakeInterceptor.ATTR_ROOM_CODE, codeUpper);
            session.getAttributes().put(WebSocketHandshakeInterceptor.ATTR_PLAYER_ID, resolvedPlayerId);

            roomService.cancelPlayerDisconnectGrace(codeUpper, resolvedPlayerId);
            sessionRegistry.register(codeUpper, resolvedPlayerId, session);
            activeRoom.bindSession(resolvedPlayerId, session.getId());

            log.info("Session {} subscribed to room {} as player {}", session.getId(), codeUpper, resolvedPlayerId);
            try {
                session.sendMessage(new TextMessage("{\"event\":\"ROOM_SUBSCRIBED\",\"roomCode\":\"" + codeUpper + "\",\"playerId\":\"" + resolvedPlayerId + "\"}"));
            } catch (Exception ignored) {}

            roomService.broadcastRoomState(codeUpper);
        } else {
            log.warn("Subscription failed: Player {} not in room {}", resolvedPlayerId, codeUpper);
        }
    }

    private void handleUnsubscribeRoom(WebSocketSession session) {
        String roomCode = (String) session.getAttributes().remove(WebSocketHandshakeInterceptor.ATTR_ROOM_CODE);
        String playerId = (String) session.getAttributes().remove(WebSocketHandshakeInterceptor.ATTR_PLAYER_ID);
        if (roomCode != null) {
            sessionRegistry.unregister(session);
            activeRoomStore.getRoom(roomCode).ifPresent(r -> {
                if (playerId != null) {
                    r.unbindSession(playerId);
                }
            });
            log.info("Session {} unsubscribed from room {}", session.getId(), roomCode);
            try {
                session.sendMessage(new TextMessage("{\"event\":\"ROOM_UNSUBSCRIBED\",\"roomCode\":\"" + roomCode + "\"}"));
            } catch (Exception ignored) {}
        }
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        sessionRegistry.unregister(session).ifPresent(meta -> {
            log.info("WebSocket connection closed for player {} in room {}: {}",
                    meta.playerId(), meta.roomCode(), status.getReason());
            roomService.handlePlayerDisconnect(meta.roomCode(), meta.playerId());
        });
    }

    @Override
    public void handleTransportError(WebSocketSession session, Throwable exception) {
        log.warn("WebSocket transport error for session {}: {}", session.getId(), exception.getMessage());
    }
}
package com.typeverse.security;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.server.HandshakeInterceptor;

import java.net.URI;
import java.util.Map;

@Component
public class WebSocketHandshakeInterceptor implements HandshakeInterceptor {

    private static final Logger log = LoggerFactory.getLogger(WebSocketHandshakeInterceptor.class);

    public static final String ATTR_PLAYER_ID = "playerId";
    public static final String ATTR_ROOM_CODE = "roomCode";
    public static final String ATTR_DISPLAY_NAME = "displayName";
    public static final String ATTR_USER_ID = "userId";

    private final GuestTokenService guestTokenService;
    private final JwtService jwtService;

    public WebSocketHandshakeInterceptor(GuestTokenService guestTokenService) {
        this(guestTokenService, null);
    }

    @Autowired
    public WebSocketHandshakeInterceptor(GuestTokenService guestTokenService,
                                         @Autowired(required = false) JwtService jwtService) {
        this.guestTokenService = guestTokenService;
        this.jwtService = jwtService;
    }

    @Override
    public boolean beforeHandshake(ServerHttpRequest request, ServerHttpResponse response,
                                   WebSocketHandler wsHandler, Map<String, Object> attributes) {
        URI uri = request.getURI();
        String query = uri.getQuery();

        if (query == null || query.isBlank()) {
            log.warn("WebSocket handshake rejected: missing query parameters");
            return false;
        }

        String token = null;
        String roomCode = null;

        for (String param : query.split("&")) {
            String[] pair = param.split("=", 2);
            if (pair.length == 2) {
                if ("token".equalsIgnoreCase(pair[0])) {
                    token = pair[1];
                } else if ("roomCode".equalsIgnoreCase(pair[0])) {
                    roomCode = pair[1];
                }
            }
        }

        if (token == null || token.isBlank()) {
            log.warn("WebSocket handshake rejected: token not provided in query");
            return false;
        }

        // 1. If roomCode provided, first try room-scoped player token
        if (roomCode != null && !roomCode.isBlank()) {
            final String finalRoomCode = roomCode.toUpperCase().trim();
            var guestPrincipalOpt = guestTokenService.validateToken(token)
                    .filter(principal -> principal.roomCode().equalsIgnoreCase(finalRoomCode));
            if (guestPrincipalOpt.isPresent()) {
                var principal = guestPrincipalOpt.get();
                attributes.put(ATTR_PLAYER_ID, principal.playerId());
                attributes.put(ATTR_ROOM_CODE, principal.roomCode());
                attributes.put(ATTR_DISPLAY_NAME, principal.displayName());
                if (principal.userId() != null) {
                    attributes.put(ATTR_USER_ID, principal.userId());
                }
                log.info("WebSocket handshake authorized for player: {} ({}) in room: {}",
                        principal.displayName(), principal.playerId(), principal.roomCode());
                return true;
            }
        }

        // 2. Validate token as JWT (for registered users)
        if (jwtService != null && jwtService.validateToken(token)) {
            Long userId = jwtService.extractUserId(token);
            String username = jwtService.extractUsername(token);
            attributes.put(ATTR_USER_ID, userId);
            attributes.put(ATTR_DISPLAY_NAME, username);
            if (roomCode != null && !roomCode.isBlank()) {
                attributes.put(ATTR_ROOM_CODE, roomCode.toUpperCase().trim());
            }
            log.info("WebSocket handshake authorized for JWT user: {} (ID: {}) room: {}",
                    username, userId, roomCode);
            return true;
        }

        // 3. Fallback: Check if player token validates even without roomCode in query
        var anyGuestOpt = guestTokenService.validateToken(token);
        if (anyGuestOpt.isPresent()) {
            var principal = anyGuestOpt.get();
            attributes.put(ATTR_PLAYER_ID, principal.playerId());
            attributes.put(ATTR_ROOM_CODE, principal.roomCode());
            attributes.put(ATTR_DISPLAY_NAME, principal.displayName());
            if (principal.userId() != null) {
                attributes.put(ATTR_USER_ID, principal.userId());
            }
            log.info("WebSocket handshake authorized for player: {} ({}) in room: {}",
                    principal.displayName(), principal.playerId(), principal.roomCode());
            return true;
        }

        log.warn("WebSocket handshake rejected: Invalid token/credentials");
        return false;
    }

    @Override
    public void afterHandshake(ServerHttpRequest request, ServerHttpResponse response,
                               WebSocketHandler wsHandler, Exception exception) {
        // Handshake complete
    }
}
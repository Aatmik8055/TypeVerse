package com.typeverse.config;

import com.typeverse.security.WebSocketHandshakeInterceptor;
import com.typeverse.websocket.RaceWebSocketHandler;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;

@Configuration
@EnableWebSocket
public class WebSocketConfig implements WebSocketConfigurer {

    private final RaceWebSocketHandler raceWebSocketHandler;
    private final WebSocketHandshakeInterceptor handshakeInterceptor;

    public WebSocketConfig(RaceWebSocketHandler raceWebSocketHandler,
                           WebSocketHandshakeInterceptor handshakeInterceptor) {
        this.raceWebSocketHandler = raceWebSocketHandler;
        this.handshakeInterceptor = handshakeInterceptor;
    }

    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        registry.addHandler(raceWebSocketHandler, "/ws/race")
                .addInterceptors(handshakeInterceptor)
                .setAllowedOriginPatterns("*");
    }
}
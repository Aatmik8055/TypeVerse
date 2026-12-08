package com.typeverse.config;

import com.typeverse.security.WebSocketHandshakeInterceptor;
import com.typeverse.websocket.RaceWebSocketHandler;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;

@Configuration
@EnableWebSocket
public class WebSocketConfig implements WebSocketConfigurer {

    private final RaceWebSocketHandler raceWebSocketHandler;
    private final WebSocketHandshakeInterceptor handshakeInterceptor;
    private final String[] allowedOriginPatterns;

    public WebSocketConfig(RaceWebSocketHandler raceWebSocketHandler,
                           WebSocketHandshakeInterceptor handshakeInterceptor,
                           @Value("${app.cors.allowed-origins:*}") String allowedOrigins) {
        this.raceWebSocketHandler = raceWebSocketHandler;
        this.handshakeInterceptor = handshakeInterceptor;
        this.allowedOriginPatterns = CorsConfig.parseOriginPatterns(allowedOrigins);
    }

    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        registry.addHandler(raceWebSocketHandler, "/ws/race")
                .addInterceptors(handshakeInterceptor)
                .setAllowedOriginPatterns(allowedOriginPatterns);
    }
}
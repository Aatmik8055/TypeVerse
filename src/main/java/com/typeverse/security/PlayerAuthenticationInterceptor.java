package com.typeverse.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

@Component
public class PlayerAuthenticationInterceptor implements HandlerInterceptor {

    public static final String PLAYER_PRINCIPAL_ATTR = "PLAYER_PRINCIPAL";
    private final GuestTokenService guestTokenService;

    public PlayerAuthenticationInterceptor(GuestTokenService guestTokenService) {
        this.guestTokenService = guestTokenService;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        String token = resolveToken(request);
        if (token != null) {
            guestTokenService.validateToken(token)
                    .ifPresent(principal -> request.setAttribute(PLAYER_PRINCIPAL_ATTR, principal));
        }
        return true;
    }

    private String resolveToken(HttpServletRequest request) {
        String customHeader = request.getHeader("X-Player-Token");
        if (customHeader != null && !customHeader.isBlank()) {
            return customHeader.trim();
        }
        String queryToken = request.getParameter("token");
        if (queryToken != null && !queryToken.isBlank()) {
            return queryToken.trim();
        }
        String authHeader = request.getHeader("Authorization");
        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            String token = authHeader.substring(7).trim();
            // A JWT has dots (header.payload.signature), while player seat tokens do not
            if (!token.contains(".")) {
                return token;
            }
        }
        return null;
    }
}
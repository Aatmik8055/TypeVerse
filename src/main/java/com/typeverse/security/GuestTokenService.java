package com.typeverse.security;

import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class GuestTokenService {

    public record GuestPrincipal(
            String playerId,
            String roomCode,
            String displayName,
            Long userId
    ) {
        public GuestPrincipal(String playerId, String roomCode, String displayName) {
            this(playerId, roomCode, displayName, null);
        }
    }

    private final Map<String, GuestPrincipal> tokenStore = new ConcurrentHashMap<>();
    private final SecureRandom secureRandom = new SecureRandom();

    /**
     * Generates a cryptographically secure opaque token for a guest player.
     */
    public String generateToken(String playerId, String roomCode, String displayName) {
        return generateToken(playerId, roomCode, displayName, null);
    }

    /**
     * Generates a cryptographically secure opaque token for a player, optionally linking userId.
     */
    public String generateToken(String playerId, String roomCode, String displayName, Long userId) {
        byte[] randomBytes = new byte[24];
        secureRandom.nextBytes(randomBytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(randomBytes);
        tokenStore.put(token, new GuestPrincipal(playerId, roomCode, displayName, userId));
        return token;
    }

    /**
     * Validates and retrieves the principal associated with a token.
     */
    public Optional<GuestPrincipal> validateToken(String token) {
        if (token == null || token.isBlank()) {
            return Optional.empty();
        }
        return Optional.ofNullable(tokenStore.get(token));
    }

    /**
     * Validates that the token corresponds to the requested roomCode.
     */
    public boolean isValidForRoom(String token, String roomCode) {
        return validateToken(token)
                .map(principal -> principal.roomCode().equalsIgnoreCase(roomCode))
                .orElse(false);
    }

    /**
     * Generates SHA-256 hash of token for safe storage in database.
     */
    public String hashToken(String token) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(token.getBytes(StandardCharsets.UTF_8));
            return Base64.getEncoder().encodeToString(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 algorithm not available", e);
        }
    }

    /**
     * Invalidate token when room closes or player leaves.
     */
    public void invalidateToken(String token) {
        if (token != null) {
            tokenStore.remove(token);
        }
    }

    /**
     * Invalidate all tokens associated with a given room code.
     */
    public void invalidateTokensForRoom(String roomCode) {
        if (roomCode == null) return;
        tokenStore.entrySet().removeIf(entry ->
                roomCode.equalsIgnoreCase(entry.getValue().roomCode()));
    }

    /**
     * Invalidate token for a specific player in a room.
     */
    public void invalidateTokenForPlayer(String roomCode, String playerId) {
        if (playerId == null) return;
        tokenStore.entrySet().removeIf(entry ->
                playerId.equals(entry.getValue().playerId()) &&
                        (roomCode == null || roomCode.equalsIgnoreCase(entry.getValue().roomCode())));
    }

    public int getActiveTokenCount() {
        return tokenStore.size();
    }
}
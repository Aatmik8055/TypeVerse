package com.typeverse.service;

import com.typeverse.dto.PlayerSummaryResponse;
import com.typeverse.entity.Player;
import com.typeverse.exception.ResourceNotFoundException;
import com.typeverse.repository.PlayerRepository;
import com.typeverse.security.GuestTokenService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class PlayerService {

    private final PlayerRepository playerRepository;
    private final GuestTokenService guestTokenService;

    public PlayerService(PlayerRepository playerRepository, GuestTokenService guestTokenService) {
        this.playerRepository = playerRepository;
        this.guestTokenService = guestTokenService;
    }

    @Transactional
    public Player createGuestPlayer(Long roomId, String roomCode, String displayName, boolean isHost, String plainToken) {
        return createPlayer(roomId, null, roomCode, displayName, isHost, plainToken);
    }

    @Transactional
    public Player createPlayer(Long roomId, Long userId, String roomCode, String displayName, boolean isHost, String plainToken) {
        String playerId = "p-" + UUID.randomUUID().toString().substring(0, 8);
        String tokenHash = guestTokenService.hashToken(plainToken);

        Player player = new Player(playerId, roomId, userId, displayName.trim(), isHost, tokenHash);
        return playerRepository.save(player);
    }

    @Transactional(readOnly = true)
    public Player getPlayer(String playerId) {
        return playerRepository.findByPlayerId(playerId)
                .orElseThrow(() -> new ResourceNotFoundException("Player not found: " + playerId));
    }

    @Transactional(readOnly = true)
    public List<PlayerSummaryResponse> getPlayersForRoom(Long roomId) {
        return playerRepository.findByRoomIdOrderByJoinedAtAsc(roomId).stream()
                .map(p -> new PlayerSummaryResponse(p.getPlayerId(), p.getDisplayName(), p.isHost(), p.getJoinedAt()))
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public long countPlayersInRoom(Long roomId) {
        return playerRepository.countByRoomId(roomId);
    }
}
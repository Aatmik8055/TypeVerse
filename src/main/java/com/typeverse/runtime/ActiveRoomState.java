package com.typeverse.runtime;

import com.typeverse.dto.PlayerSummaryResponse;
import com.typeverse.entity.RoomStatus;

import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicBoolean;

public class ActiveRoomState {

    private final String roomCode;
    private final Long roomId;
    private final int maxPlayers;
    private volatile String hostPlayerId;
    private volatile Long hostUserId;
    private volatile RoomStatus status;
    private final Object stateLock = new Object();
    private final AtomicBoolean terminated = new AtomicBoolean(false);
    private final List<String> playerOrder = new CopyOnWriteArrayList<>();
    private final Map<String, String> playerDisplayNames = new ConcurrentHashMap<>();
    private final Map<String, Long> playerUserIds = new ConcurrentHashMap<>();
    private final Map<String, String> playerSessions = new ConcurrentHashMap<>();
    private volatile ActiveRaceState activeRaceState;
    private volatile long lastActivityMillis = System.currentTimeMillis();

    public ActiveRoomState(String roomCode, Long roomId, int maxPlayers, String hostPlayerId, String hostDisplayName) {
        this(roomCode, roomId, maxPlayers, hostPlayerId, hostDisplayName, null);
    }

    public ActiveRoomState(String roomCode, Long roomId, int maxPlayers, String hostPlayerId, String hostDisplayName,
                           Long hostUserId) {
        this.roomCode = roomCode;
        this.roomId = roomId;
        this.maxPlayers = maxPlayers;
        this.hostPlayerId = hostPlayerId;
        this.hostUserId = hostUserId;
        this.status = RoomStatus.WAITING;
        if (hostPlayerId != null) {
            this.playerDisplayNames.put(hostPlayerId, hostDisplayName);
            if (!this.playerOrder.contains(hostPlayerId)) {
                this.playerOrder.add(hostPlayerId);
            }
            if (hostUserId != null) {
                this.playerUserIds.put(hostPlayerId, hostUserId);
            }
        }
    }

    public boolean isTerminated() {
        return terminated.get();
    }

    public Object getStateLock() {
        return stateLock;
    }

    public boolean markTerminated() {
        return terminated.compareAndSet(false, true);
    }

    public synchronized boolean addPlayer(String playerId, String displayName) {
        return addPlayer(playerId, displayName, null);
    }

    public synchronized boolean addPlayer(String playerId, String displayName, Long userId) {
        if (isTerminated() || status == RoomStatus.CANCELLED) {
            return false;
        }

        // Idempotent rejoining: if player is already in room, update display name and return true
        if (playerDisplayNames.containsKey(playerId)) {
            playerDisplayNames.put(playerId, displayName);
            if (userId != null) {
                playerUserIds.put(playerId, userId);
            }
            if (!playerOrder.contains(playerId)) {
                playerOrder.add(playerId);
            }
            return true;
        }

        if (playerDisplayNames.size() >= maxPlayers) {
            return false;
        }
        if (status != RoomStatus.WAITING && status != RoomStatus.READY) {
            return false;
        }

        playerDisplayNames.put(playerId, displayName);
        if (!playerOrder.contains(playerId)) {
            playerOrder.add(playerId);
        }
        if (userId != null) {
            playerUserIds.put(playerId, userId);
        }
        if (playerDisplayNames.size() >= maxPlayers) {
            this.status = RoomStatus.READY;
        }
        touch();
        return true;
    }

    public synchronized Optional<String> findPlayerIdByUserId(Long userId) {
        if (userId == null) {
            return Optional.empty();
        }
        for (Map.Entry<String, Long> entry : playerUserIds.entrySet()) {
            if (userId.equals(entry.getValue())) {
                return Optional.of(entry.getKey());
            }
        }
        return Optional.empty();
    }

    public synchronized boolean removePlayer(String playerId) {
        if (playerId == null) {
            return false;
        }
        boolean removed = (playerDisplayNames.remove(playerId) != null);
        playerUserIds.remove(playerId);
        playerSessions.remove(playerId);
        playerOrder.remove(playerId);

        if (!removed) {
            return false;
        }

        if (status == RoomStatus.READY && playerDisplayNames.size() < maxPlayers) {
            this.status = RoomStatus.WAITING;
        }

        // Reassign host if the host player left or disconnected
        if (playerId.equals(hostPlayerId)) {
            if (!playerOrder.isEmpty()) {
                this.hostPlayerId = playerOrder.get(0);
                this.hostUserId = playerUserIds.get(hostPlayerId);
            } else {
                this.hostPlayerId = null;
                this.hostUserId = null;
            }
        }

        if (playerDisplayNames.isEmpty()) {
            this.status = RoomStatus.CANCELLED;
        }
        touch();

        return true;
    }

    public List<PlayerSummaryResponse> getParticipants() {
        List<PlayerSummaryResponse> list = new ArrayList<>();
        LocalDateTime now = LocalDateTime.now();
        for (String pId : playerOrder) {
            String name = playerDisplayNames.get(pId);
            if (name != null) {
                boolean isHost = pId.equals(hostPlayerId);
                list.add(new PlayerSummaryResponse(pId, name, isHost, now));
            }
        }
        return list;
    }

    public boolean canStart() {
        return (getCurrentPlayerCount() >= 2 && (status == RoomStatus.WAITING || status == RoomStatus.READY));
    }

    public void bindSession(String playerId, String sessionId) {
        if (playerId != null && sessionId != null) {
            playerSessions.put(playerId, sessionId);
            touch();
        }
    }

    public void unbindSession(String playerId) {
        playerSessions.remove(playerId);
        touch();
    }

    public void touch() {
        this.lastActivityMillis = System.currentTimeMillis();
    }

    public long getIdleMillis() {
        return System.currentTimeMillis() - lastActivityMillis;
    }

    public int getBoundSessionCount() {
        return playerSessions.size();
    }

    public boolean hasSession(String playerId) {
        return playerId != null && playerSessions.containsKey(playerId);
    }

    public boolean isFull() {
        return playerDisplayNames.size() >= maxPlayers;
    }

    public boolean hasPlayer(String playerId) {
        return playerId != null && playerDisplayNames.containsKey(playerId);
    }

    public int getCurrentPlayerCount() {
        return playerDisplayNames.size();
    }

    public String getRoomCode() {
        return roomCode;
    }

    public Long getRoomId() {
        return roomId;
    }

    public int getMaxPlayers() {
        return maxPlayers;
    }

    public String getHostPlayerId() {
        return hostPlayerId;
    }

    public void setHostPlayerId(String hostPlayerId) {
        this.hostPlayerId = hostPlayerId;
    }

    public Long getHostUserId() {
        return hostUserId;
    }

    public void setHostUserId(Long hostUserId) {
        this.hostUserId = hostUserId;
        if (hostPlayerId != null && hostUserId != null) {
            this.playerUserIds.put(hostPlayerId, hostUserId);
        }
    }

    public Long getPlayerUserId(String playerId) {
        return playerUserIds.get(playerId);
    }

    public RoomStatus getStatus() {
        return status;
    }

    public void setStatus(RoomStatus status) {
        this.status = status;
        touch();
    }

    public Map<String, String> getPlayerDisplayNames() {
        return Collections.unmodifiableMap(playerDisplayNames);
    }

    public Map<String, String> getPlayerSessions() {
        return Collections.unmodifiableMap(playerSessions);
    }

    public List<String> getPlayerOrder() {
        return Collections.unmodifiableList(playerOrder);
    }

    public ActiveRaceState getActiveRaceState() {
        return activeRaceState;
    }

    public void setActiveRaceState(ActiveRaceState activeRaceState) {
        this.activeRaceState = activeRaceState;
    }
}
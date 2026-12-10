package com.typeverse.service;

import com.typeverse.dto.*;
import com.typeverse.entity.Player;
import com.typeverse.entity.Room;
import com.typeverse.entity.RoomStatus;
import com.typeverse.exception.BusinessException;
import com.typeverse.exception.ResourceNotFoundException;
import com.typeverse.repository.PlayerRepository;
import com.typeverse.repository.RoomRepository;
import com.typeverse.runtime.ActiveRoomState;
import com.typeverse.runtime.ActiveRoomStore;
import com.typeverse.security.GuestTokenService;
import com.typeverse.websocket.RoomBroadcastService;
import com.typeverse.websocket.WebSocketSessionRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.WebSocketSession;

import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.*;

@Service
public class RoomService {

    private static final Logger log = LoggerFactory.getLogger(RoomService.class);
    public static final String INSTANCE_ID = UUID.randomUUID().toString().substring(0, 8);

    private final ScheduledExecutorService disconnectScheduler = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "room-disconnect-scheduler");
        t.setDaemon(true);
        return t;
    });

    private final Map<String, ScheduledFuture<?>> pendingDisconnectTasks = new ConcurrentHashMap<>();

    @jakarta.annotation.PreDestroy
    public void shutdown() {
        disconnectScheduler.shutdownNow();
        pendingDisconnectTasks.clear();
    }

    private final RoomRepository roomRepository;
    private final PlayerRepository playerRepository;
    private final RoomCodeGenerator roomCodeGenerator;
    private final PlayerService playerService;
    private final GuestTokenService guestTokenService;
    private final ActiveRoomStore activeRoomStore;
    private final RoomBroadcastService broadcastService;
    private final WebSocketSessionRegistry sessionRegistry;
    private ObjectProvider<RoomService> selfProvider;

    @Autowired(required = false)
    public void setSelfProvider(ObjectProvider<RoomService> selfProvider) {
        this.selfProvider = selfProvider;
    }

    public RoomService(RoomRepository roomRepository,
                       RoomCodeGenerator roomCodeGenerator,
                       PlayerService playerService,
                       GuestTokenService guestTokenService,
                       ActiveRoomStore activeRoomStore,
                       RoomBroadcastService broadcastService) {
        this(roomRepository, null, roomCodeGenerator, playerService, guestTokenService, activeRoomStore, broadcastService, null);
    }

    public RoomService(RoomRepository roomRepository,
                       PlayerRepository playerRepository,
                       RoomCodeGenerator roomCodeGenerator,
                       PlayerService playerService,
                       GuestTokenService guestTokenService,
                       ActiveRoomStore activeRoomStore,
                       RoomBroadcastService broadcastService) {
        this(roomRepository, playerRepository, roomCodeGenerator, playerService, guestTokenService, activeRoomStore, broadcastService, null);
    }

    @Autowired
    public RoomService(RoomRepository roomRepository,
                       @Autowired(required = false) PlayerRepository playerRepository,
                       RoomCodeGenerator roomCodeGenerator,
                       PlayerService playerService,
                       GuestTokenService guestTokenService,
                       ActiveRoomStore activeRoomStore,
                       RoomBroadcastService broadcastService,
                       @Autowired(required = false) WebSocketSessionRegistry sessionRegistry) {
        this.roomRepository = roomRepository;
        this.playerRepository = playerRepository;
        this.roomCodeGenerator = roomCodeGenerator;
        this.playerService = playerService;
        this.guestTokenService = guestTokenService;
        this.activeRoomStore = activeRoomStore;
        this.broadcastService = broadcastService;
        this.sessionRegistry = sessionRegistry;
    }

    @Transactional
    public CreateRoomResponse createRoom(CreateRoomRequest request) {
        return createRoom(request, null);
    }

    @Transactional
    public CreateRoomResponse createRoom(CreateRoomRequest request, Long userId) {
        String roomCode = roomCodeGenerator.generateUniqueRoomCode();
        int capacity = request.getMaxPlayers();
        String resolvedDisplayName = (request.getDisplayName() != null && !request.getDisplayName().isBlank())
                ? request.getDisplayName().trim()
                : "Player";

        // 1. Persist Room
        Room room = new Room(roomCode, capacity);
        Room savedRoom = roomRepository.save(room);

        // 2. Generate host credentials and player
        String tempPlayerId = "p-" + UUID.randomUUID().toString().substring(0, 8);
        String token = (userId != null)
                ? guestTokenService.generateToken(tempPlayerId, roomCode, resolvedDisplayName, userId)
                : guestTokenService.generateToken(tempPlayerId, roomCode, resolvedDisplayName);

        Player hostPlayer = (userId != null)
                ? playerService.createPlayer(savedRoom.getId(), userId, roomCode, resolvedDisplayName, true, token)
                : playerService.createGuestPlayer(savedRoom.getId(), roomCode, resolvedDisplayName, true, token);

        // Update token principal with accurate player ID
        guestTokenService.invalidateToken(token);
        String finalToken = (userId != null)
                ? guestTokenService.generateToken(hostPlayer.getPlayerId(), roomCode, resolvedDisplayName, userId)
                : guestTokenService.generateToken(hostPlayer.getPlayerId(), roomCode, resolvedDisplayName);

        // 3. Register in ActiveRoomStore (Host is player 1)
        ActiveRoomState activeRoom = new ActiveRoomState(
                roomCode, savedRoom.getId(), capacity, hostPlayer.getPlayerId(), resolvedDisplayName, userId);
        activeRoomStore.registerRoom(activeRoom);

        String safeRoomCode = roomCode.replaceAll("[\\r\\n\\t]", "_");
        String safeDisplayName = resolvedDisplayName.replaceAll("[\\r\\n\\t]", "_");
        log.info("[BACKEND {}] ROOM_CREATE: Room {} created by {} (UserId: {}, HostPlayerId: {}, Capacity: {})",
                INSTANCE_ID, safeRoomCode, safeDisplayName, userId, hostPlayer.getPlayerId(), capacity);

        return new CreateRoomResponse(
                roomCode,
                hostPlayer.getPlayerId(),
                finalToken,
                capacity,
                1,
                RoomStatus.WAITING
        );
    }

    @Transactional
    public JoinRoomResponse joinRoom(String roomCode, JoinRoomRequest request) {
        return joinRoom(roomCode, request, null);
    }

    @Transactional
    public JoinRoomResponse joinRoom(String roomCode, JoinRoomRequest request, Long userId) {
        String codeUpper = roomCode.toUpperCase().trim();
        String resolvedDisplayName = (request.getDisplayName() != null && !request.getDisplayName().isBlank())
                ? request.getDisplayName().trim()
                : "Racer";

        // 1. Verify room in active store (or recover from DB)
        ActiveRoomState activeRoom = getOrRecoverActiveRoom(codeUpper);

        if (activeRoom.isTerminated() || activeRoom.getStatus() == RoomStatus.CANCELLED) {
            throw new ResourceNotFoundException("Room no longer exists");
        }

        // 2. Check for idempotent rejoining: if user already in room, do not duplicate
        if (userId != null) {
            Optional<String> existingId = activeRoom.findPlayerIdByUserId(userId);
            if (existingId.isPresent()) {
                String pId = existingId.get();
                String existingToken = guestTokenService.generateToken(pId, codeUpper, resolvedDisplayName, userId);
                activeRoom.addPlayer(pId, resolvedDisplayName, userId);
                broadcastRoomState(codeUpper);
                String safeCode = codeUpper.replaceAll("[\\r\\n\\t]", "_");
                log.info("User {} rejoined room {} as existing player {}", userId, safeCode, pId);
                return new JoinRoomResponse(codeUpper, pId, existingToken, resolvedDisplayName, activeRoom.getStatus());
            }
        }

        // 3. Validate room status and capacity
        if (activeRoom.getStatus() == RoomStatus.RUNNING) {
            throw new BusinessException("Cannot join: The race is already in progress");
        }
        if (activeRoom.getStatus() == RoomStatus.FINISHED) {
            throw new BusinessException("Cannot join: The race has already ended");
        }
        if (activeRoom.isFull()) {
            throw new BusinessException("Room is already full (Capacity: " + activeRoom.getMaxPlayers() + ")");
        }

        // 4. Generate credentials & persist player
        String tempPlayerId = "p-" + UUID.randomUUID().toString().substring(0, 8);
        String token = (userId != null)
                ? guestTokenService.generateToken(tempPlayerId, codeUpper, resolvedDisplayName, userId)
                : guestTokenService.generateToken(tempPlayerId, codeUpper, resolvedDisplayName);

        Player player = (userId != null)
                ? playerService.createPlayer(activeRoom.getRoomId(), userId, codeUpper, resolvedDisplayName, false, token)
                : playerService.createGuestPlayer(activeRoom.getRoomId(), codeUpper, resolvedDisplayName, false, token);

        guestTokenService.invalidateToken(token);
        String finalToken = (userId != null)
                ? guestTokenService.generateToken(player.getPlayerId(), codeUpper, resolvedDisplayName, userId)
                : guestTokenService.generateToken(player.getPlayerId(), codeUpper, resolvedDisplayName);

        // 5. Update ActiveRoomState
        boolean added = activeRoom.addPlayer(player.getPlayerId(), player.getDisplayName(), userId);
        if (!added) {
            if (activeRoom.isTerminated() || activeRoom.getStatus() == RoomStatus.CANCELLED) {
                throw new ResourceNotFoundException("Room no longer exists");
            }
            if (activeRoom.isFull()) {
                throw new BusinessException("Room is already full (Capacity: " + activeRoom.getMaxPlayers() + ")");
            }
            throw new BusinessException("Cannot join: Room is not accepting players");
        }

        // 6. Broadcast authoritative ROOM_UPDATE to all connected room members
        broadcastRoomState(codeUpper);

        String safeCode = codeUpper.replaceAll("[\\r\\n\\t]", "_");
        String safeName = player.getDisplayName() != null ? player.getDisplayName().replaceAll("[\\r\\n\\t]", "_") : "Racer";
        log.info("[BACKEND {}] ROOM_JOIN: Player {} joined room {} (Total: {}/{})",
                INSTANCE_ID, safeName, safeCode, activeRoom.getCurrentPlayerCount(), activeRoom.getMaxPlayers());

        return new JoinRoomResponse(
                codeUpper,
                player.getPlayerId(),
                finalToken,
                player.getDisplayName(),
                activeRoom.getStatus()
        );
    }

    public void cancelPlayerDisconnectGrace(String roomCode, String playerId) {
        if (roomCode == null || playerId == null) return;
        String taskKey = roomCode.toUpperCase().trim() + ":" + playerId;
        ScheduledFuture<?> future = pendingDisconnectTasks.remove(taskKey);
        if (future != null && !future.isDone()) {
            future.cancel(false);
            log.debug("[BACKEND {}] Cancelled pending disconnect grace timer for {}", INSTANCE_ID, taskKey);
        }
    }

    public void cancelDisconnectTasksForRoom(String roomCode) {
        if (roomCode == null) return;
        String prefix = roomCode.toUpperCase().trim() + ":";
        Iterator<Map.Entry<String, ScheduledFuture<?>>> it = pendingDisconnectTasks.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<String, ScheduledFuture<?>> entry = it.next();
            if (entry.getKey().startsWith(prefix)) {
                ScheduledFuture<?> future = entry.getValue();
                if (future != null && !future.isDone()) {
                    future.cancel(false);
                }
                it.remove();
            }
        }
    }

    public void terminateRoom(ActiveRoomState activeRoom) {
        if (activeRoom == null) return;
        if (!activeRoom.markTerminated()) {
            return;
        }

        String codeUpper = activeRoom.getRoomCode().toUpperCase();
        activeRoom.setStatus(RoomStatus.CANCELLED);

        cancelDisconnectTasksForRoom(codeUpper);

        if (guestTokenService != null) {
            guestTokenService.invalidateTokensForRoom(codeUpper);
        }

        activeRoomStore.removeRoom(codeUpper);

        try {
            roomRepository.findByRoomCode(codeUpper).ifPresent(r -> {
                if (r.getStatus() != RoomStatus.FINISHED) {
                    r.setStatus(RoomStatus.CANCELLED);
                    roomRepository.save(r);
                }
            });
            deletePlayersForRoom(activeRoom.getRoomId());
        } catch (Exception e) {
            log.error("[BACKEND {}] Error updating room {} to CANCELLED in DB: {}", INSTANCE_ID, codeUpper, e.getMessage());
        }

        if (sessionRegistry != null) {
            try {
                Set<WebSocketSession> sessions = sessionRegistry.getSessionsForRoom(codeUpper);
                for (WebSocketSession s : sessions) {
                    try {
                        sessionRegistry.unregister(s);
                        if (s.isOpen()) {
                            s.close(CloseStatus.NORMAL);
                        }
                    } catch (Exception ignored) {}
                }
            } catch (Exception e) {
                log.warn("[BACKEND {}] Error cleaning up sessions for room {}: {}", INSTANCE_ID, codeUpper, e.getMessage());
            }
        }

        log.info("[BACKEND {}] ROOM_TERMINATED: Room {} has been cleanly terminated and removed from active storage",
                INSTANCE_ID, codeUpper);
    }

    @Transactional
    public void leaveRoom(String roomCode, String playerId, Long userId) {
        performLeaveRoom(roomCode, playerId, userId);
    }

    private void performLeaveRoom(String roomCode, String playerId, Long userId) {
        if (roomCode == null) return;
        String codeUpper = roomCode.toUpperCase().trim();

        Optional<ActiveRoomState> roomOpt = activeRoomStore.getRoom(codeUpper);
        if (roomOpt.isEmpty()) {
            return;
        }
        ActiveRoomState activeRoom = roomOpt.get();

        synchronized (activeRoom.getStateLock()) {
            if (activeRoom.isTerminated()) {
                return;
            }

            String resolvedPlayerId = playerId;
            if (resolvedPlayerId == null && userId != null) {
                resolvedPlayerId = activeRoom.findPlayerIdByUserId(userId).orElse(null);
            }

            if (resolvedPlayerId == null || !activeRoom.hasPlayer(resolvedPlayerId)) {
                log.debug("No active player found to remove for room {}, playerId {}, userId {}",
                        codeUpper, resolvedPlayerId, userId);
                return;
            }

            cancelPlayerDisconnectGrace(codeUpper, resolvedPlayerId);

            if (guestTokenService != null) {
                guestTokenService.invalidateTokenForPlayer(codeUpper, resolvedPlayerId);
            }

            boolean wasHost = resolvedPlayerId.equals(activeRoom.getHostPlayerId());
            String removedName = activeRoom.getPlayerDisplayNames().get(resolvedPlayerId);

            activeRoom.removePlayer(resolvedPlayerId);

            if (playerRepository != null) {
                try {
                    playerRepository.findByPlayerId(resolvedPlayerId).ifPresent(playerRepository::delete);
                } catch (Exception e) {
                    log.warn("Could not delete player {} from DB: {}", resolvedPlayerId, e.getMessage());
                }
            }

            String safeRemovedName = removedName != null ? removedName.replaceAll("[\\r\\n\\t]", "_") : "Player";
            String safePlayerId = resolvedPlayerId.replaceAll("[\\r\\n\\t]", "_");
            String safeCode = codeUpper.replaceAll("[\\r\\n\\t]", "_");
            log.info("[BACKEND {}] ROOM_LEAVE: Player {} ({}) left room {}. Remaining players: {}",
                    INSTANCE_ID, safeRemovedName, safePlayerId, safeCode, activeRoom.getCurrentPlayerCount());

            if (activeRoom.getCurrentPlayerCount() == 0) {
                terminateRoom(activeRoom);
            } else {
                if (wasHost && playerRepository != null) {
                    String newHostId = activeRoom.getHostPlayerId();
                    if (newHostId != null) {
                        try {
                            playerRepository.findByPlayerId(newHostId).ifPresent(p -> {
                                p.setHost(true);
                                playerRepository.save(p);
                                log.info("[BACKEND {}] Promoted player {} ({}) to new host of room {}",
                                        INSTANCE_ID, p.getDisplayName(), newHostId, codeUpper);
                            });
                        } catch (Exception e) {
                            log.warn("Could not update new host in DB: {}", e.getMessage());
                        }
                    }
                }
                broadcastRoomState(codeUpper);
            }
        }
    }

    public void handlePlayerDisconnect(String roomCode, String playerId) {
        if (roomCode == null || playerId == null) return;
        String codeUpper = roomCode.toUpperCase().trim();

        activeRoomStore.getRoom(codeUpper).ifPresent(activeRoom -> {
            synchronized (activeRoom.getStateLock()) {
                if (activeRoom.isTerminated() || !activeRoom.hasPlayer(playerId)) {
                    return;
                }
                activeRoom.unbindSession(playerId);
                log.info("[BACKEND {}] WS_DISCONNECT: Player {} unbound session in room {} (Status: {}). Starting 15s grace window...",
                        INSTANCE_ID, playerId, codeUpper, activeRoom.getStatus());

                if (activeRoom.getStatus() == RoomStatus.WAITING || activeRoom.getStatus() == RoomStatus.READY) {
                    String taskKey = codeUpper + ":" + playerId;
                    ScheduledFuture<?> future = disconnectScheduler.schedule(() -> {
                        pendingDisconnectTasks.remove(taskKey);
                        try {
                            Optional<ActiveRoomState> curOpt = activeRoomStore.getRoom(codeUpper);
                            if (curOpt.isPresent()) {
                                ActiveRoomState cur = curOpt.get();
                                if (!cur.hasSession(playerId)) {
                                    log.info("[BACKEND {}] GRACE EXPIRED: Evicting disconnected player {} from room {}",
                                            INSTANCE_ID, playerId, codeUpper);
                                    evictDisconnectedPlayer(codeUpper, playerId);
                                } else {
                                    log.info("[BACKEND {}] GRACE CANCELLED: Player {} reconnected to room {}!",
                                            INSTANCE_ID, playerId, codeUpper);
                                }
                            }
                        } catch (Exception e) {
                            log.error("[BACKEND {}] Error in disconnect grace cleanup: ", INSTANCE_ID, e);
                        }
                    }, 15, TimeUnit.SECONDS);

                    ScheduledFuture<?> prev = pendingDisconnectTasks.put(taskKey, future);
                    if (prev != null && !prev.isDone()) {
                        prev.cancel(false);
                    }
                } else if (activeRoom.getStatus() == RoomStatus.FINISHED) {
                    String taskKey = codeUpper + ":" + playerId;
                    ScheduledFuture<?> future = disconnectScheduler.schedule(() -> {
                        pendingDisconnectTasks.remove(taskKey);
                        try {
                            Optional<ActiveRoomState> curOpt = activeRoomStore.getRoom(codeUpper);
                            if (curOpt.isPresent() && !curOpt.get().hasSession(playerId)) {
                                evictDisconnectedPlayer(codeUpper, playerId);
                            }
                        } catch (Exception e) {
                            log.error("[BACKEND {}] Error in finished room disconnect cleanup: ", INSTANCE_ID, e);
                        }
                    }, 20, TimeUnit.SECONDS);

                    ScheduledFuture<?> prev = pendingDisconnectTasks.put(taskKey, future);
                    if (prev != null && !prev.isDone()) {
                        prev.cancel(false);
                    }
                } else {
                    log.info("[BACKEND {}] Disconnect during active race for player {} in room {} (remaining WS sessions: {})",
                            INSTANCE_ID, playerId, codeUpper, activeRoom.getBoundSessionCount());
                    if (activeRoom.getBoundSessionCount() == 0) {
                        String taskKey = codeUpper + ":ALL_OFFLINE";
                        ScheduledFuture<?> future = disconnectScheduler.schedule(() -> {
                            pendingDisconnectTasks.remove(taskKey);
                            activeRoomStore.getRoom(codeUpper).ifPresent(cur -> {
                                if (cur.getBoundSessionCount() == 0 && cur.getStatus() == RoomStatus.RUNNING) {
                                    log.info("[BACKEND {}] All players abandoned running room {}. Cancelling.",
                                            INSTANCE_ID, codeUpper);
                                    terminateRoom(cur);
                                }
                            });
                        }, 30, TimeUnit.SECONDS);

                        ScheduledFuture<?> prev = pendingDisconnectTasks.put(taskKey, future);
                        if (prev != null && !prev.isDone()) {
                            prev.cancel(false);
                        }
                    }
                }
            }
        });
    }

    public void broadcastRoomState(String roomCode) {
        if (roomCode == null) return;
        String codeUpper = roomCode.toUpperCase().trim();

        activeRoomStore.getRoom(codeUpper).ifPresent(activeRoom -> {
            List<PlayerSummaryResponse> participants = activeRoom.getParticipants();
            boolean canStart = activeRoom.canStart();

            RoomStateMessage stateMessage = new RoomStateMessage(
                    codeUpper,
                    activeRoom.getMaxPlayers(),
                    activeRoom.getCurrentPlayerCount(),
                    activeRoom.getStatus(),
                    activeRoom.getHostPlayerId(),
                    canStart,
                    participants
            );

            broadcastService.broadcastToRoom(codeUpper, stateMessage);
        });
    }

    @Transactional(readOnly = true)
    public RoomDetailsResponse getRoomDetails(String roomCode) {
        String codeUpper = roomCode.toUpperCase().trim();
        ActiveRoomState activeRoom = getOrRecoverActiveRoom(codeUpper);

        return new RoomDetailsResponse(
                codeUpper,
                activeRoom.getMaxPlayers(),
                activeRoom.getCurrentPlayerCount(),
                activeRoom.getStatus(),
                activeRoom.getHostPlayerId(),
                activeRoom.canStart(),
                activeRoom.getParticipants()
        );
    }

    public ActiveRoomState getOrRecoverActiveRoom(String roomCode) {
        if (roomCode == null) {
            throw new ResourceNotFoundException("Room not found. Please check the room code and try again.");
        }
        String codeUpper = roomCode.toUpperCase().trim();

        Optional<ActiveRoomState> activeOpt = activeRoomStore.getRoom(codeUpper);
        if (activeOpt.isPresent()) {
            ActiveRoomState activeRoom = activeOpt.get();
            if (activeRoom.isTerminated() || activeRoom.getStatus() == RoomStatus.CANCELLED || activeRoom.getCurrentPlayerCount() == 0) {
                terminateRoom(activeRoom);
                throw new ResourceNotFoundException("Room no longer exists");
            }
            return activeRoom;
        }

        Room room = roomRepository.findByRoomCode(codeUpper)
                .orElseThrow(() -> new ResourceNotFoundException("Room not found. Please check the room code and try again."));

        if (room.getStatus() == RoomStatus.CANCELLED) {
            throw new ResourceNotFoundException("Room no longer exists");
        }
        if (room.getStatus() == RoomStatus.FINISHED) {
            throw new BusinessException("This room is already closed");
        }

        List<Player> dbPlayers = (playerRepository != null)
                ? playerRepository.findByRoomIdOrderByJoinedAtAsc(room.getId())
                : List.of();

        if (dbPlayers.isEmpty()) {
            room.setStatus(RoomStatus.CANCELLED);
            roomRepository.save(room);
            throw new ResourceNotFoundException("Room no longer exists");
        }

        Player hostP = dbPlayers.stream().filter(Player::isHost).findFirst()
                .orElse(dbPlayers.get(0));

        ActiveRoomState recovered = new ActiveRoomState(
                room.getRoomCode(), room.getId(), room.getMaxPlayers(), hostP.getPlayerId(), hostP.getDisplayName(), hostP.getUserId());
        for (Player p : dbPlayers) {
            if (!p.getPlayerId().equals(hostP.getPlayerId())) {
                recovered.addPlayer(p.getPlayerId(), p.getDisplayName(), p.getUserId());
            }
        }
        activeRoomStore.registerRoom(recovered);
        return recovered;
    }

    /**
     * Cleans up leftover empty or stale rooms in PostgreSQL once when the app starts.
     */
    @EventListener(ApplicationReadyEvent.class)
    @Transactional
    public void cleanupOrphanedRoomsOnStartup() {
        try {
            int emptyCancelled = roomRepository.cancelEmptyRooms();
            int staleCancelled = roomRepository.cancelStaleRoomsBefore(LocalDateTime.now().minusMinutes(30));
            int orphanedPlayers = (playerRepository != null) ? playerRepository.deleteOrphanedPlayersInClosedRooms() : 0;
            if (emptyCancelled > 0 || staleCancelled > 0 || orphanedPlayers > 0) {
                log.info("[BACKEND {}] Startup room cleanup: emptyCancelled={}, staleCancelled={}, orphanedPlayersDeleted={}",
                        INSTANCE_ID, emptyCancelled, staleCancelled, orphanedPlayers);
            }
        } catch (Exception e) {
            log.warn("[BACKEND {}] Startup room cleanup deferred: {}", INSTANCE_ID, e.getMessage());
        }
    }

    /**
     * Inspects only in-memory active rooms so Neon stays asleep whenever zero rooms are active.
     */
    @Scheduled(fixedDelay = 60_000)
    public void reapIdleOrAbandonedRooms() {
        for (ActiveRoomState room : activeRoomStore.getAllRooms()) {
            if (room.isTerminated()) {
                activeRoomStore.removeRoom(room.getRoomCode());
                continue;
            }
            long idleMs = room.getIdleMillis();
            boolean noPlayers = room.getCurrentPlayerCount() == 0;
            boolean neverConnectedOrAbandoned = room.getBoundSessionCount() == 0 && idleMs > 60_000;
            boolean idleLobbyExpired = (room.getStatus() == RoomStatus.WAITING || room.getStatus() == RoomStatus.READY)
                    && idleMs > 15 * 60_000L;

            if (noPlayers || neverConnectedOrAbandoned || idleLobbyExpired) {
                log.info("[BACKEND {}] Reaping abandoned/idle room {} (players={}, wsSessions={}, idleMs={})",
                        INSTANCE_ID, room.getRoomCode(), room.getCurrentPlayerCount(), room.getBoundSessionCount(), idleMs);
                terminateRoom(room);
            } else if (room.getStatus() == RoomStatus.FINISHED && idleMs > 5 * 60_000L) {
                activeRoomStore.removeRoom(room.getRoomCode());
                deletePlayersForRoom(room.getRoomId());
            }
        }
    }

    private void evictDisconnectedPlayer(String codeUpper, String playerId) {
        RoomService proxy = (selfProvider != null) ? selfProvider.getIfAvailable() : null;
        if (proxy != null && proxy != this) {
            proxy.leaveRoom(codeUpper, playerId, null);
        } else {
            performLeaveRoom(codeUpper, playerId, null);
        }
    }

    private void deletePlayersForRoom(Long roomId) {
        if (playerRepository == null || roomId == null) {
            return;
        }
        try {
            List<Player> remaining = playerRepository.findByRoomIdOrderByJoinedAtAsc(roomId);
            if (!remaining.isEmpty()) {
                playerRepository.deleteAll(remaining);
            }
        } catch (Exception e) {
            log.warn("[BACKEND {}] Could not clean up players for room {}: {}", INSTANCE_ID, roomId, e.getMessage());
        }
    }
}
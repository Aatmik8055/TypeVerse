package com.typeverse.runtime;

import com.typeverse.entity.RaceStatus;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

public class ActiveRaceState {

    private final Long raceId;
    private final Long roomId;
    private final String roomCode;
    private final String sentence;
    private final AtomicReference<RaceStatus> status = new AtomicReference<>(RaceStatus.PENDING);
    private final Map<String, ActivePlayerRaceState> playerStates = new ConcurrentHashMap<>();
    private final AtomicBoolean resultsSaved = new AtomicBoolean(false);
    private final Object raceLock = new Object();

    private LocalDateTime startedAt;
    private LocalDateTime finishedAt;
    private String winnerPlayerId;

    public ActiveRaceState(Long raceId, Long roomId, String roomCode, String sentence) {
        this.raceId = raceId;
        this.roomId = roomId;
        this.roomCode = roomCode;
        this.sentence = sentence;
    }

    public void addPlayer(String playerId, String displayName) {
        addPlayer(playerId, displayName, null);
    }

    public void addPlayer(String playerId, String displayName, Long userId) {
        playerStates.put(playerId, new ActivePlayerRaceState(playerId, displayName, userId));
    }

    public ActivePlayerRaceState getPlayerState(String playerId) {
        return playerStates.get(playerId);
    }

    public Collection<ActivePlayerRaceState> getAllPlayerStates() {
        return playerStates.values();
    }

    public void startRace(LocalDateTime startTime) {
        synchronized (raceLock) {
            this.startedAt = startTime;
            this.status.set(RaceStatus.RUNNING);
        }
    }

    /**
     * Atomically transitions the race from RUNNING to FINISHED.
     * Guarantees that exactly one participant is recorded as the winner.
     */
    public boolean tryFinishRace(String playerId, LocalDateTime finishTime) {
        synchronized (raceLock) {
            if (this.status.get() == RaceStatus.RUNNING) {
                this.status.set(RaceStatus.FINISHED);
                this.finishedAt = finishTime;
                this.winnerPlayerId = playerId;

                ActivePlayerRaceState winnerState = playerStates.get(playerId);
                if (winnerState != null) {
                    winnerState.markFinished(finishTime);
                }
                return true;
            }
            return false;
        }
    }

    public boolean isRunning() {
        return this.status.get() == RaceStatus.RUNNING;
    }

    public boolean isFinished() {
        return this.status.get() == RaceStatus.FINISHED;
    }

    public Long getRaceId() {
        return raceId;
    }

    public Long getRoomId() {
        return roomId;
    }

    public String getRoomCode() {
        return roomCode;
    }

    public String getSentence() {
        return sentence;
    }

    public boolean markResultsSaved() {
        return resultsSaved.compareAndSet(false, true);
    }

    public boolean areResultsSaved() {
        return resultsSaved.get();
    }

    public RaceStatus getStatus() {
        return status.get();
    }

    public void setStatus(RaceStatus newStatus) {
        this.status.set(newStatus);
    }

    public LocalDateTime getStartedAt() {
        return startedAt;
    }

    public LocalDateTime getFinishedAt() {
        return finishedAt;
    }

    public String getWinnerPlayerId() {
        return winnerPlayerId;
    }

    public Object getRaceLock() {
        return raceLock;
    }
}
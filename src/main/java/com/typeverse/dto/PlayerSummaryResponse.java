package com.typeverse.dto;

import java.time.LocalDateTime;

public class PlayerSummaryResponse {

    private String playerId;
    private String displayName;
    private boolean isHost;
    private LocalDateTime joinedAt;

    public PlayerSummaryResponse() {
    }

    public PlayerSummaryResponse(String playerId, String displayName, boolean isHost, LocalDateTime joinedAt) {
        this.playerId = playerId;
        this.displayName = displayName;
        this.isHost = isHost;
        this.joinedAt = joinedAt;
    }

    public String getPlayerId() {
        return playerId;
    }

    public void setPlayerId(String playerId) {
        this.playerId = playerId;
    }

    public String getDisplayName() {
        return displayName;
    }

    public void setDisplayName(String displayName) {
        this.displayName = displayName;
    }

    public boolean isHost() {
        return isHost;
    }

    public void setHost(boolean host) {
        this.isHost = host;
    }

    public void setIsHost(boolean isHost) {
        this.isHost = isHost;
    }

    public LocalDateTime getJoinedAt() {
        return joinedAt;
    }

    public void setJoinedAt(LocalDateTime joinedAt) {
        this.joinedAt = joinedAt;
    }
}
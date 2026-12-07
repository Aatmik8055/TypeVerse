package com.typeverse.dto;

import com.typeverse.entity.RoomStatus;

public class JoinRoomResponse {

    private String roomCode;
    private String playerId;
    private String playerCredential;
    private String displayName;
    private RoomStatus status;

    public JoinRoomResponse() {
    }

    public JoinRoomResponse(String roomCode, String playerId, String playerCredential,
                            String displayName, RoomStatus status) {
        this.roomCode = roomCode;
        this.playerId = playerId;
        this.playerCredential = playerCredential;
        this.displayName = displayName;
        this.status = status;
    }

    public String getRoomCode() {
        return roomCode;
    }

    public void setRoomCode(String roomCode) {
        this.roomCode = roomCode;
    }

    public String getPlayerId() {
        return playerId;
    }

    public void setPlayerId(String playerId) {
        this.playerId = playerId;
    }

    public String getPlayerCredential() {
        return playerCredential;
    }

    public void setPlayerCredential(String playerCredential) {
        this.playerCredential = playerCredential;
    }

    public String getDisplayName() {
        return displayName;
    }

    public void setDisplayName(String displayName) {
        this.displayName = displayName;
    }

    public RoomStatus getStatus() {
        return status;
    }

    public void setStatus(RoomStatus status) {
        this.status = status;
    }
}
package com.typeverse.dto;

import com.typeverse.entity.RoomStatus;

public class CreateRoomResponse {

    private String roomCode;
    private String playerId;
    private String playerCredential;
    private int maxPlayers;
    private int currentPlayers;
    private RoomStatus status;

    public CreateRoomResponse() {
    }

    public CreateRoomResponse(String roomCode, String playerId, String playerCredential,
                              int maxPlayers, int currentPlayers, RoomStatus status) {
        this.roomCode = roomCode;
        this.playerId = playerId;
        this.playerCredential = playerCredential;
        this.maxPlayers = maxPlayers;
        this.currentPlayers = currentPlayers;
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

    public int getMaxPlayers() {
        return maxPlayers;
    }

    public void setMaxPlayers(int maxPlayers) {
        this.maxPlayers = maxPlayers;
    }

    public int getCurrentPlayers() {
        return currentPlayers;
    }

    public void setCurrentPlayers(int currentPlayers) {
        this.currentPlayers = currentPlayers;
    }

    public RoomStatus getStatus() {
        return status;
    }

    public void setStatus(RoomStatus status) {
        this.status = status;
    }
}
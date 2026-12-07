package com.typeverse.dto;

import com.typeverse.entity.RoomStatus;

import java.util.ArrayList;
import java.util.List;

public class RoomStateMessage {

    private String event = "ROOM_UPDATE";
    private String roomCode;
    private int maxPlayers;
    private int currentPlayers;
    private RoomStatus status;
    private String hostPlayerId;
    private boolean canStart;
    private List<PlayerSummaryResponse> participants = new ArrayList<>();

    public RoomStateMessage() {
    }

    public RoomStateMessage(String roomCode, int maxPlayers, int currentPlayers,
                            RoomStatus status, String hostPlayerId, boolean canStart,
                            List<PlayerSummaryResponse> participants) {
        this.event = "ROOM_UPDATE";
        this.roomCode = roomCode;
        this.maxPlayers = maxPlayers;
        this.currentPlayers = currentPlayers;
        this.status = status;
        this.hostPlayerId = hostPlayerId;
        this.canStart = canStart;
        this.participants = participants;
    }

    public String getEvent() {
        return event;
    }

    public void setEvent(String event) {
        this.event = event;
    }

    public String getRoomCode() {
        return roomCode;
    }

    public void setRoomCode(String roomCode) {
        this.roomCode = roomCode;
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

    public String getHostPlayerId() {
        return hostPlayerId;
    }

    public void setHostPlayerId(String hostPlayerId) {
        this.hostPlayerId = hostPlayerId;
    }

    public boolean isCanStart() {
        return canStart;
    }

    public void setCanStart(boolean canStart) {
        this.canStart = canStart;
    }

    public List<PlayerSummaryResponse> getParticipants() {
        return participants;
    }

    public void setParticipants(List<PlayerSummaryResponse> participants) {
        this.participants = participants;
    }
}
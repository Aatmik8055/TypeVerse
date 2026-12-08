package com.typeverse.dto;

import java.util.List;

public class RaceFinishedMessage {

    private String event = "RACE_FINISHED";
    private Long raceId;
    private String roomCode;
    private String winnerPlayerId;
    private String winnerDisplayName;
    private List<RaceResultResponse.PlayerResultDto> results;

    public RaceFinishedMessage() {
    }

    public RaceFinishedMessage(Long raceId, String roomCode, String winnerPlayerId,
                               String winnerDisplayName, List<RaceResultResponse.PlayerResultDto> results) {
        this.raceId = raceId;
        this.roomCode = roomCode;
        this.winnerPlayerId = winnerPlayerId;
        this.winnerDisplayName = winnerDisplayName;
        this.results = results;
    }

    public String getEvent() {
        return event;
    }

    public void setEvent(String event) {
        this.event = event;
    }

    public Long getRaceId() {
        return raceId;
    }

    public void setRaceId(Long raceId) {
        this.raceId = raceId;
    }

    public String getRoomCode() {
        return roomCode;
    }

    public void setRoomCode(String roomCode) {
        this.roomCode = roomCode;
    }

    public String getWinnerPlayerId() {
        return winnerPlayerId;
    }

    public void setWinnerPlayerId(String winnerPlayerId) {
        this.winnerPlayerId = winnerPlayerId;
    }

    public String getWinnerDisplayName() {
        return winnerDisplayName;
    }

    public void setWinnerDisplayName(String winnerDisplayName) {
        this.winnerDisplayName = winnerDisplayName;
    }

    public List<RaceResultResponse.PlayerResultDto> getResults() {
        return results;
    }

    public void setResults(List<RaceResultResponse.PlayerResultDto> results) {
        this.results = results;
    }
}
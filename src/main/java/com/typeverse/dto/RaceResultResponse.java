package com.typeverse.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.LocalDateTime;
import java.util.List;

public class RaceResultResponse {

    public record PlayerResultDto(
            String playerId,
            String displayName,
            int rank,
            double progress,
            int correctCharacters,
            double wpm,
            double accuracy,
            @JsonProperty("isWinner") boolean isWinner
    ) {
        @JsonProperty("winner")
        public boolean winner() {
            return isWinner;
        }
    }

    private Long raceId;
    private String roomCode;
    private String winnerPlayerId;
    private String winnerDisplayName;
    private LocalDateTime finishedAt;
    private List<PlayerResultDto> standings;

    public RaceResultResponse() {
    }

    public RaceResultResponse(Long raceId, String roomCode, String winnerPlayerId,
                              String winnerDisplayName, LocalDateTime finishedAt,
                              List<PlayerResultDto> standings) {
        this.raceId = raceId;
        this.roomCode = roomCode;
        this.winnerPlayerId = winnerPlayerId;
        this.winnerDisplayName = winnerDisplayName;
        this.finishedAt = finishedAt;
        this.standings = standings;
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

    public LocalDateTime getFinishedAt() {
        return finishedAt;
    }

    public void setFinishedAt(LocalDateTime finishedAt) {
        this.finishedAt = finishedAt;
    }

    public List<PlayerResultDto> getStandings() {
        return standings;
    }

    public void setStandings(List<PlayerResultDto> standings) {
        this.standings = standings;
    }
}
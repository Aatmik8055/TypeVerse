package com.typeverse.dto;

import com.typeverse.entity.RaceStatus;

import java.time.LocalDateTime;

public class RaceStatusResponse {

    private Long raceId;
    private Long roomId;
    private RaceStatus status;
    private String sentence;
    private LocalDateTime startedAt;
    private LocalDateTime finishedAt;
    private String winnerPlayerId;

    public RaceStatusResponse() {
    }

    public RaceStatusResponse(Long raceId, Long roomId, RaceStatus status, String sentence,
                              LocalDateTime startedAt, LocalDateTime finishedAt, String winnerPlayerId) {
        this.raceId = raceId;
        this.roomId = roomId;
        this.status = status;
        this.sentence = sentence;
        this.startedAt = startedAt;
        this.finishedAt = finishedAt;
        this.winnerPlayerId = winnerPlayerId;
    }

    public Long getRaceId() {
        return raceId;
    }

    public void setRaceId(Long raceId) {
        this.raceId = raceId;
    }

    public Long getRoomId() {
        return roomId;
    }

    public void setRoomId(Long roomId) {
        this.roomId = roomId;
    }

    public RaceStatus getStatus() {
        return status;
    }

    public void setStatus(RaceStatus status) {
        this.status = status;
    }

    public String getSentence() {
        return sentence;
    }

    public void setSentence(String sentence) {
        this.sentence = sentence;
    }

    public LocalDateTime getStartedAt() {
        return startedAt;
    }

    public void setStartedAt(LocalDateTime startedAt) {
        this.startedAt = startedAt;
    }

    public LocalDateTime getFinishedAt() {
        return finishedAt;
    }

    public void setFinishedAt(LocalDateTime finishedAt) {
        this.finishedAt = finishedAt;
    }

    public String getWinnerPlayerId() {
        return winnerPlayerId;
    }

    public void setWinnerPlayerId(String winnerPlayerId) {
        this.winnerPlayerId = winnerPlayerId;
    }
}
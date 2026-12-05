package com.typeverse.dto;

import java.time.LocalDateTime;

public class UserRaceHistoryResponse {

    private Long userId;
    private Long raceId;
    private int rank;
    private double wpm;
    private double accuracy;
    private double progress;
    private boolean winner;
    private boolean completed;
    private LocalDateTime completedAt;
    private LocalDateTime racedAt;

    public UserRaceHistoryResponse() {
    }

    public UserRaceHistoryResponse(Long raceId, int rank, double wpm, double accuracy,
                                   double progress, boolean winner, boolean completed, LocalDateTime racedAt) {
        this(null, raceId, rank, wpm, accuracy, progress, winner, completed, racedAt, racedAt);
    }

    public UserRaceHistoryResponse(Long userId, Long raceId, int rank, double wpm, double accuracy,
                                   double progress, boolean winner, boolean completed,
                                   LocalDateTime completedAt, LocalDateTime racedAt) {
        this.userId = userId;
        this.raceId = raceId;
        this.rank = rank;
        this.wpm = wpm;
        this.accuracy = accuracy;
        this.progress = progress;
        this.winner = winner;
        this.completed = completed;
        this.completedAt = completedAt;
        this.racedAt = racedAt;
    }

    public Long getUserId() {
        return userId;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
    }

    public LocalDateTime getCompletedAt() {
        return completedAt;
    }

    public void setCompletedAt(LocalDateTime completedAt) {
        this.completedAt = completedAt;
    }

    public Long getRaceId() {
        return raceId;
    }

    public void setRaceId(Long raceId) {
        this.raceId = raceId;
    }

    public int getRank() {
        return rank;
    }

    public void setRank(int rank) {
        this.rank = rank;
    }

    public double getWpm() {
        return wpm;
    }

    public void setWpm(double wpm) {
        this.wpm = wpm;
    }

    public double getAccuracy() {
        return accuracy;
    }

    public void setAccuracy(double accuracy) {
        this.accuracy = accuracy;
    }

    public double getProgress() {
        return progress;
    }

    public void setProgress(double progress) {
        this.progress = progress;
    }

    public boolean isWinner() {
        return winner;
    }

    public void setWinner(boolean winner) {
        this.winner = winner;
    }

    public boolean isCompleted() {
        return completed;
    }

    public void setCompleted(boolean completed) {
        this.completed = completed;
    }

    public LocalDateTime getRacedAt() {
        return racedAt;
    }

    public void setRacedAt(LocalDateTime racedAt) {
        this.racedAt = racedAt;
    }
}
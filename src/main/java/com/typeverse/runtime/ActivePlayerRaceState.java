package com.typeverse.runtime;

import java.time.LocalDateTime;

public class ActivePlayerRaceState {

    private final String playerId;
    private final String displayName;
    private final Long userId;
    private int correctCharacters = 0;
    private int totalKeystrokes = 0;
    private int errorKeystrokes = 0;
    private double progress = 0.0;
    private double wpm = 0.0;
    private double accuracy = 100.0;
    private long lastSequence = 0;
    private boolean finished = false;
    private LocalDateTime completedAt;

    public ActivePlayerRaceState(String playerId, String displayName) {
        this(playerId, displayName, null);
    }

    public ActivePlayerRaceState(String playerId, String displayName, Long userId) {
        this.playerId = playerId;
        this.displayName = displayName;
        this.userId = userId;
    }

    public Long getUserId() {
        return userId;
    }

    public synchronized void recordKeyStroke(boolean isCorrect, int newCorrectChars, double newProgress,
                                             double currentWpm, double currentAccuracy, long sequence) {
        this.totalKeystrokes++;
        if (!isCorrect) {
            this.errorKeystrokes++;
        } else {
            this.correctCharacters = newCorrectChars;
            this.progress = newProgress;
        }
        this.wpm = currentWpm;
        this.accuracy = currentAccuracy;
        this.lastSequence = sequence;
    }

    public synchronized void markFinished(LocalDateTime finishTime) {
        this.finished = true;
        this.completedAt = finishTime;
        this.progress = 1.0;
    }

    public String getPlayerId() {
        return playerId;
    }

    public String getDisplayName() {
        return displayName;
    }

    public synchronized int getCorrectCharacters() {
        return correctCharacters;
    }

    public synchronized int getTotalKeystrokes() {
        return totalKeystrokes;
    }

    public synchronized int getErrorKeystrokes() {
        return errorKeystrokes;
    }

    public synchronized double getProgress() {
        return progress;
    }

    public synchronized double getWpm() {
        return wpm;
    }

    public synchronized double getAccuracy() {
        return accuracy;
    }

    public synchronized long getLastSequence() {
        return lastSequence;
    }

    public synchronized boolean isFinished() {
        return finished;
    }

    public synchronized LocalDateTime getCompletedAt() {
        return completedAt;
    }
}
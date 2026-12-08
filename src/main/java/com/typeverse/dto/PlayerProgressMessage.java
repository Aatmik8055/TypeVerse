package com.typeverse.dto;

public class PlayerProgressMessage {

    private String event = "PLAYER_PROGRESS";
    private String playerId;
    private String displayName;
    private int correctCharacters;
    private int totalCharacters;
    private double progress;
    private double wpm;
    private double accuracy;

    public PlayerProgressMessage() {
    }

    public PlayerProgressMessage(String playerId, String displayName, int correctCharacters,
                                 int totalCharacters, double progress, double wpm, double accuracy) {
        this.playerId = playerId;
        this.displayName = displayName;
        this.correctCharacters = correctCharacters;
        this.totalCharacters = totalCharacters;
        this.progress = progress;
        this.wpm = wpm;
        this.accuracy = accuracy;
    }

    public String getEvent() {
        return event;
    }

    public void setEvent(String event) {
        this.event = event;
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

    public int getCorrectCharacters() {
        return correctCharacters;
    }

    public void setCorrectCharacters(int correctCharacters) {
        this.correctCharacters = correctCharacters;
    }

    public int getTotalCharacters() {
        return totalCharacters;
    }

    public void setTotalCharacters(int totalCharacters) {
        this.totalCharacters = totalCharacters;
    }

    public double getProgress() {
        return progress;
    }

    public void setProgress(double progress) {
        this.progress = progress;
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
}
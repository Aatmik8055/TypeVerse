package com.typeverse.dto;

public class UserProfileResponse {

    private Long userId;
    private String username;
    private String fullName;
    private String email;
    private int totalRaces;
    private int totalWins;
    private int totalLosses;
    private double avgWpm;
    private double bestWpm;
    private double avgAccuracy;

    public UserProfileResponse() {
    }

    public UserProfileResponse(Long userId, String username, String fullName, String email,
                               int totalRaces, int totalWins, double avgWpm, double bestWpm, double avgAccuracy) {
        this(userId, username, fullName, email, totalRaces, totalWins, Math.max(0, totalRaces - totalWins), avgWpm, bestWpm, avgAccuracy);
    }

    public UserProfileResponse(Long userId, String username, String fullName, String email,
                               int totalRaces, int totalWins, int totalLosses, double avgWpm, double bestWpm, double avgAccuracy) {
        this.userId = userId;
        this.username = username;
        this.fullName = fullName;
        this.email = email;
        this.totalRaces = totalRaces;
        this.totalWins = totalWins;
        this.totalLosses = totalLosses;
        this.avgWpm = avgWpm;
        this.bestWpm = bestWpm;
        this.avgAccuracy = avgAccuracy;
    }

    public Long getUserId() {
        return userId;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getFullName() {
        return fullName;
    }

    public void setFullName(String fullName) {
        this.fullName = fullName;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public int getTotalRaces() {
        return totalRaces;
    }

    public void setTotalRaces(int totalRaces) {
        this.totalRaces = totalRaces;
    }

    public int getTotalWins() {
        return totalWins;
    }

    public void setTotalWins(int totalWins) {
        this.totalWins = totalWins;
    }

    public int getTotalLosses() {
        return totalLosses;
    }

    public void setTotalLosses(int totalLosses) {
        this.totalLosses = totalLosses;
    }

    public double getAvgWpm() {
        return avgWpm;
    }

    public void setAvgWpm(double avgWpm) {
        this.avgWpm = avgWpm;
    }

    public double getBestWpm() {
        return bestWpm;
    }

    public void setBestWpm(double bestWpm) {
        this.bestWpm = bestWpm;
    }

    public double getAvgAccuracy() {
        return avgAccuracy;
    }

    public void setAvgAccuracy(double avgAccuracy) {
        this.avgAccuracy = avgAccuracy;
    }
}
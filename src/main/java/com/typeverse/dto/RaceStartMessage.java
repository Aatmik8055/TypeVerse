package com.typeverse.dto;

import java.util.ArrayList;
import java.util.List;

public class RaceStartMessage {

    private String event = "RACE_START";
    private Long raceId;
    private String roomCode;
    private String sentence;
    private int characterCount;
    private int countdownSeconds = 3;
    private List<PlayerSummaryResponse> participants = new ArrayList<>();

    public RaceStartMessage() {
    }

    public RaceStartMessage(Long raceId, String roomCode, String sentence, int characterCount, int countdownSeconds) {
        this(raceId, roomCode, sentence, characterCount, countdownSeconds, new ArrayList<>());
    }

    public RaceStartMessage(Long raceId, String roomCode, String sentence, int characterCount, int countdownSeconds,
                            List<PlayerSummaryResponse> participants) {
        this.raceId = raceId;
        this.roomCode = roomCode;
        this.sentence = sentence;
        this.characterCount = characterCount;
        this.countdownSeconds = countdownSeconds;
        this.participants = participants;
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

    public String getSentence() {
        return sentence;
    }

    public void setSentence(String sentence) {
        this.sentence = sentence;
    }

    public int getCharacterCount() {
        return characterCount;
    }

    public void setCharacterCount(int characterCount) {
        this.characterCount = characterCount;
    }

    public int getCountdownSeconds() {
        return countdownSeconds;
    }

    public void setCountdownSeconds(int countdownSeconds) {
        this.countdownSeconds = countdownSeconds;
    }

    public List<PlayerSummaryResponse> getParticipants() {
        return participants;
    }

    public void setParticipants(List<PlayerSummaryResponse> participants) {
        this.participants = participants;
    }
}
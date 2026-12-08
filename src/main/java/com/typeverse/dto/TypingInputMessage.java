package com.typeverse.dto;

public class TypingInputMessage {

    private String event = "TYPING_INPUT";
    private Long raceId;
    private long sequence;
    private String action = "CHARACTER";
    private String value;

    public TypingInputMessage() {
    }

    public TypingInputMessage(Long raceId, long sequence, String action, String value) {
        this.raceId = raceId;
        this.sequence = sequence;
        this.action = action;
        this.value = value;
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

    public long getSequence() {
        return sequence;
    }

    public void setSequence(long sequence) {
        this.sequence = sequence;
    }

    public String getAction() {
        return action;
    }

    public void setAction(String action) {
        this.action = action;
    }

    public String getValue() {
        return value;
    }

    public void setValue(String value) {
        this.value = value;
    }
}
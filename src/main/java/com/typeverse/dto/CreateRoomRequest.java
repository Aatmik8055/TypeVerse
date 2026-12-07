package com.typeverse.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class CreateRoomRequest {

    @NotBlank(message = "Display name cannot be empty")
    @Size(min = 2, max = 25, message = "Display name must be between 2 and 25 characters")
    private String displayName;

    @Min(value = 2, message = "Room capacity must be at least 2 players")
    @Max(value = 10, message = "Room capacity cannot exceed 10 players")
    private int maxPlayers = 4;

    public CreateRoomRequest() {
    }

    public CreateRoomRequest(String displayName, int maxPlayers) {
        this.displayName = displayName;
        this.maxPlayers = maxPlayers;
    }

    public String getDisplayName() {
        return displayName;
    }

    public void setDisplayName(String displayName) {
        this.displayName = displayName;
    }

    public int getMaxPlayers() {
        return maxPlayers;
    }

    public void setMaxPlayers(int maxPlayers) {
        this.maxPlayers = maxPlayers;
    }
}
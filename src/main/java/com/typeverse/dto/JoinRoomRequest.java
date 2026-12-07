package com.typeverse.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class JoinRoomRequest {

    @NotBlank(message = "Display name cannot be empty")
    @Size(min = 2, max = 25, message = "Display name must be between 2 and 25 characters")
    private String displayName;

    public JoinRoomRequest() {
    }

    public JoinRoomRequest(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }

    public void setDisplayName(String displayName) {
        this.displayName = displayName;
    }
}
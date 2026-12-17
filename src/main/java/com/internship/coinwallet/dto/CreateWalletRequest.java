package com.internship.coinwallet.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class CreateWalletRequest {

    @NotBlank(message = "Player ID is required")
    @Size(max = 100, message = "Player ID cannot exceed 100 characters")
    private String playerId;

    public String getPlayerId() {
        return playerId;
    }

    public void setPlayerId(String playerId) {
        this.playerId = playerId;
    }
}
package com.internship.coinwallet.dto;

import java.time.LocalDateTime;

public class WalletResponse {

    private String playerId;
    private Long balance;
    private LocalDateTime createdAt;

    public WalletResponse() {
    }

    public WalletResponse(String playerId, Long balance, LocalDateTime createdAt) {
        this.playerId = playerId;
        this.balance = balance;
        this.createdAt = createdAt;
    }

    public String getPlayerId() {
        return playerId;
    }

    public void setPlayerId(String playerId) {
        this.playerId = playerId;
    }

    public Long getBalance() {
        return balance;
    }

    public void setBalance(Long balance) {
        this.balance = balance;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
}
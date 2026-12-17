package com.internship.coinwallet.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "wallet_transactions")
public class WalletTransaction {

@Id
@GeneratedValue(strategy = GenerationType.IDENTITY)
private Long id;

@Column(name = "wallet_id", nullable = false)
private Long walletId;

@Column(name = "transaction_type", nullable = false, length = 20)
private String transactionType;

@Column(nullable = false)
private Long amount;

@Column(name = "balance_after", nullable = false)
private Long balanceAfter;

@Column(length = 255)
private String reason;

@Column(name = "idempotency_key", nullable = false, length = 100)
private String idempotencyKey;

@Column(name = "created_at", nullable = false)
private LocalDateTime createdAt;

@PrePersist
public void prePersist() {
    if (createdAt == null) {
        createdAt = LocalDateTime.now();
    }
}

// Getters and Setters

public Long getId() {
    return id;
}

public void setId(Long id) {
    this.id = id;
}

public Long getWalletId() {
    return walletId;
}

public void setWalletId(Long walletId) {
    this.walletId = walletId;
}

public String getTransactionType() {
    return transactionType;
}

public void setTransactionType(String transactionType) {
    this.transactionType = transactionType;
}

public Long getAmount() {
    return amount;
}

public void setAmount(Long amount) {
    this.amount = amount;
}

public Long getBalanceAfter() {
    return balanceAfter;
}

public void setBalanceAfter(Long balanceAfter) {
    this.balanceAfter = balanceAfter;
}

public String getReason() {
    return reason;
}

public void setReason(String reason) {
    this.reason = reason;
}

public String getIdempotencyKey() {
    return idempotencyKey;
}

public void setIdempotencyKey(String idempotencyKey) {
    this.idempotencyKey = idempotencyKey;
}

public LocalDateTime getCreatedAt() {
    return createdAt;
}

public void setCreatedAt(LocalDateTime createdAt) {
    this.createdAt = createdAt;
}

}
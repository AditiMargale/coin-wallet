package com.internship.coinwallet.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.Modifying;

import jakarta.persistence.LockModeType;

import com.internship.coinwallet.entity.Wallet;

public interface WalletRepository extends JpaRepository<Wallet, Long> {

    Optional<Wallet> findByPlayerId(String playerId);

    boolean existsByPlayerId(String playerId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT w FROM Wallet w WHERE w.playerId = :playerId")
    Optional<Wallet> findByPlayerIdWithLock(
            @Param("playerId") String playerId);
    
    @Modifying
    @Query(value = """
        INSERT INTO wallets (player_id, balance)
        VALUES (:playerId, 0)
        ON CONFLICT (player_id) DO NOTHING
        """, nativeQuery = true)
    int createWalletIfAbsent(@Param("playerId") String playerId);
    
    }
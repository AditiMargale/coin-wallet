package com.internship.coinwallet.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import com.internship.coinwallet.entity.WalletTransaction;


public interface WalletTransactionRepository
        extends JpaRepository<WalletTransaction, Long> {

    Optional<WalletTransaction> findByWalletIdAndIdempotencyKey(
            Long walletId, String idempotencyKey);

    Page<WalletTransaction> findByWalletIdOrderByCreatedAtDesc(
            Long walletId, Pageable pageable);
    List<WalletTransaction> findByWalletIdOrderByCreatedAtDescIdDesc(
            Long walletId);
    Page<WalletTransaction> findByWalletIdOrderByCreatedAtDescIdDesc(
            Long walletId, Pageable pageable);
}

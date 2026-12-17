package com.internship.coinwallet.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.internship.coinwallet.entity.IdempotencyRequest;

public interface IdempotencyRequestRepository
        extends JpaRepository<IdempotencyRequest, Long> {

    Optional<IdempotencyRequest> findByRequestScopeAndIdempotencyKey(
            String requestScope, String idempotencyKey);

    @Modifying
    @Query(value = """
            INSERT INTO idempotency_requests
            (request_scope, idempotency_key, request_hash)
            VALUES (:scope, :key, :hash)
            ON CONFLICT (request_scope, idempotency_key) DO NOTHING
            """, nativeQuery = true)
    int insertIfAbsent(
            @Param("scope") String scope,
            @Param("key") String key,
            @Param("hash") String hash);
}
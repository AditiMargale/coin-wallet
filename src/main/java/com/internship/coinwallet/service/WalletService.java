package com.internship.coinwallet.service;

import org.springframework.stereotype.Service;

import com.internship.coinwallet.repository.WalletRepository;
import com.internship.coinwallet.repository.WalletTransactionRepository;
import com.internship.coinwallet.repository.IdempotencyRequestRepository;
import org.springframework.transaction.annotation.Transactional;

import com.internship.coinwallet.dto.CreateWalletRequest;
import com.internship.coinwallet.dto.WalletResponse;
import com.internship.coinwallet.entity.Wallet;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;

import org.springframework.http.HttpStatus;

import com.internship.coinwallet.dto.TransactionRequest;
import com.internship.coinwallet.dto.TransactionResponse;
import com.internship.coinwallet.entity.IdempotencyRequest;
import com.internship.coinwallet.entity.WalletTransaction;
import com.internship.coinwallet.exception.ApiException;
import com.internship.coinwallet.dto.TransferRequest;
import com.internship.coinwallet.dto.TransferResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

@Service
public class WalletService {

    private final WalletRepository walletRepository;
    private final WalletTransactionRepository transactionRepository;
    private final IdempotencyRequestRepository idempotencyRepository;
    private final ObjectMapper objectMapper;

    public WalletService(
            WalletRepository walletRepository,
            WalletTransactionRepository transactionRepository,
            IdempotencyRequestRepository idempotencyRepository,
            ObjectMapper objectMapper) {

        this.walletRepository = walletRepository;
        this.transactionRepository = transactionRepository;
        this.idempotencyRepository = idempotencyRepository;
        this.objectMapper = objectMapper;
    }    
    
    @Transactional
    public WalletResponse createWallet(CreateWalletRequest request) {

        walletRepository.createWalletIfAbsent(request.getPlayerId());

        Wallet wallet = walletRepository.findByPlayerId(request.getPlayerId())
                .orElseThrow(() -> new RuntimeException("Wallet creation failed"));

        return new WalletResponse(
                wallet.getPlayerId(),
                wallet.getBalance(),
                wallet.getCreatedAt()
        );
    }
    
    @Transactional(readOnly = true)
    public WalletResponse getWallet(String playerId) {

        Wallet wallet = walletRepository.findByPlayerId(playerId)
        		.orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "WALLET_NOT_FOUND"));

        return new WalletResponse(
                wallet.getPlayerId(),
                wallet.getBalance(),
                wallet.getCreatedAt()
        );
    }
    
    String generateHash(
            String playerId,
            String operation,
            TransactionRequest request) {

        try {
            String data = playerId + "|" + operation + "|"
                    + request.getAmount() + "|" + request.getReason();

            MessageDigest digest = MessageDigest.getInstance("SHA-256");

            return HexFormat.of().formatHex(
                    digest.digest(data.getBytes(StandardCharsets.UTF_8))
            );

        } catch (Exception e) {
            throw new RuntimeException("Unable to generate request hash", e);
        }
    }
    
    String generateTransferHash(TransferRequest request) {

        try {
            String data = "TRANSFER|"
                    + request.getFromPlayerId() + "|"
                    + request.getToPlayerId() + "|"
                    + request.getAmount();

            MessageDigest digest = MessageDigest.getInstance("SHA-256");

            return HexFormat.of().formatHex(
                    digest.digest(data.getBytes(StandardCharsets.UTF_8))
            );

        } catch (Exception e) {
            throw new RuntimeException("Unable to generate transfer hash", e);
        }
    }
    
    @Transactional
    public TransactionResponse credit(String playerId, TransactionRequest request) {

        String scope = "wallet:" + playerId + ":credit";
        String hash = generateHash(playerId, "CREDIT", request);

        // Reserve the idempotency key
        idempotencyRepository.insertIfAbsent(
                scope, request.getIdempotencyKey(), hash);

        IdempotencyRequest idempotency = idempotencyRepository
                .findByRequestScopeAndIdempotencyKey(
                        scope, request.getIdempotencyKey())
                .orElseThrow(() -> new RuntimeException("Idempotency record not found"));

        // Check whether this key was previously used
        if (!idempotency.getRequestHash().equals(hash)) {
            throw new ApiException(HttpStatus.CONFLICT, "IDEMPOTENCY_CONFLICT");
        }

        // Return the original response for repeated requests
        if (idempotency.getResponseBody() != null) {
            try {
                return objectMapper.readValue(
                        idempotency.getResponseBody(),
                        TransactionResponse.class);
            } catch (Exception e) {
                throw new RuntimeException("Unable to read stored response", e);
            }
        }

        // Lock the wallet before updating its balance
        Wallet wallet = walletRepository.findByPlayerIdWithLock(playerId)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.NOT_FOUND, "WALLET_NOT_FOUND"));

        long newBalance = wallet.getBalance() + request.getAmount();

        wallet.setBalance(newBalance);
        walletRepository.save(wallet);

        // Create the ledger entry
        WalletTransaction transaction = new WalletTransaction();
        transaction.setWalletId(wallet.getId());
        transaction.setTransactionType("CREDIT");
        transaction.setAmount(request.getAmount());
        transaction.setBalanceAfter(newBalance);
        transaction.setReason(request.getReason());
        transaction.setIdempotencyKey(request.getIdempotencyKey());

        transaction = transactionRepository.save(transaction);

        // Prepare the response
        TransactionResponse response = new TransactionResponse();
        response.setId(transaction.getId());
        response.setPlayerId(playerId);
        response.setTransactionType("CREDIT");
        response.setAmount(request.getAmount());
        response.setBalanceAfter(newBalance);
        response.setReason(request.getReason());
        response.setIdempotencyKey(request.getIdempotencyKey());
        response.setCreatedAt(transaction.getCreatedAt());

        // Store the original response for future duplicate requests
        try {
            idempotency.setResponseBody(objectMapper.writeValueAsString(response));
            idempotency.setHttpStatus(HttpStatus.OK.value());
            idempotencyRepository.save(idempotency);
        } catch (Exception e) {
            throw new RuntimeException("Unable to store idempotency response", e);
        }

        return response;
    }
    
    @Transactional
    public TransactionResponse debit(String playerId, TransactionRequest request) {

        String scope = "wallet:" + playerId + ":debit";
        String hash = generateHash(playerId, "DEBIT", request);

        idempotencyRepository.insertIfAbsent(
                scope, request.getIdempotencyKey(), hash);

        IdempotencyRequest idempotency = idempotencyRepository
                .findByRequestScopeAndIdempotencyKey(
                        scope, request.getIdempotencyKey())
                .orElseThrow(() -> new RuntimeException("Idempotency record not found"));

        if (!idempotency.getRequestHash().equals(hash)) {
            throw new ApiException(HttpStatus.CONFLICT, "IDEMPOTENCY_CONFLICT");
        }

        if (idempotency.getResponseBody() != null) {
            try {
                return objectMapper.readValue(
                        idempotency.getResponseBody(),
                        TransactionResponse.class);
            } catch (Exception e) {
                throw new RuntimeException("Unable to read stored response", e);
            }
        }

        Wallet wallet = walletRepository.findByPlayerIdWithLock(playerId)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.NOT_FOUND, "WALLET_NOT_FOUND"));

        // Check available balance
        if (wallet.getBalance() < request.getAmount()) {
            throw new ApiException(
                    HttpStatus.CONFLICT, "INSUFFICIENT_FUNDS");
        }

        long newBalance = wallet.getBalance() - request.getAmount();

        wallet.setBalance(newBalance);
        walletRepository.save(wallet);

        WalletTransaction transaction = new WalletTransaction();
        transaction.setWalletId(wallet.getId());
        transaction.setTransactionType("DEBIT");
        transaction.setAmount(request.getAmount());
        transaction.setBalanceAfter(newBalance);
        transaction.setReason(request.getReason());
        transaction.setIdempotencyKey(request.getIdempotencyKey());

        transaction = transactionRepository.save(transaction);

        TransactionResponse response = new TransactionResponse();
        response.setId(transaction.getId());
        response.setPlayerId(playerId);
        response.setTransactionType("DEBIT");
        response.setAmount(request.getAmount());
        response.setBalanceAfter(newBalance);
        response.setReason(request.getReason());
        response.setIdempotencyKey(request.getIdempotencyKey());
        response.setCreatedAt(transaction.getCreatedAt());

        try {
            idempotency.setResponseBody(objectMapper.writeValueAsString(response));
            idempotency.setHttpStatus(HttpStatus.OK.value());
            idempotencyRepository.save(idempotency);
        } catch (Exception e) {
            throw new RuntimeException("Unable to store idempotency response", e);
        }

        return response;
    }
    
    @Transactional
    public TransferResponse transfer(TransferRequest request) {

        String fromPlayer = request.getFromPlayerId();
        String toPlayer = request.getToPlayerId();

        // A player cannot transfer coins to themselves
        if (fromPlayer.equals(toPlayer)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "SELF_TRANSFER_NOT_ALLOWED");
        }

        String scope = "transfer";
        String hash = generateTransferHash(request);

        idempotencyRepository.insertIfAbsent(
                scope, request.getIdempotencyKey(), hash);

        IdempotencyRequest idempotency = idempotencyRepository
                .findByRequestScopeAndIdempotencyKey(
                        scope, request.getIdempotencyKey())
                .orElseThrow(() -> new RuntimeException("Idempotency record not found"));

        if (!idempotency.getRequestHash().equals(hash)) {
            throw new ApiException(HttpStatus.CONFLICT, "IDEMPOTENCY_CONFLICT");
        }

        // Return the original result for a repeated request
        if (idempotency.getResponseBody() != null) {
            try {
                return objectMapper.readValue(
                        idempotency.getResponseBody(),
                        TransferResponse.class);
            } catch (Exception e) {
                throw new RuntimeException("Unable to read stored response", e);
            }
        }

        // Lock both wallets in alphabetical playerId order to prevent deadlocks
        String firstPlayer = fromPlayer.compareTo(toPlayer) < 0
                ? fromPlayer : toPlayer;

        String secondPlayer = fromPlayer.compareTo(toPlayer) < 0
                ? toPlayer : fromPlayer;

        Wallet firstWallet = walletRepository.findByPlayerIdWithLock(firstPlayer)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.NOT_FOUND, "WALLET_NOT_FOUND"));

        Wallet secondWallet = walletRepository.findByPlayerIdWithLock(secondPlayer)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.NOT_FOUND, "WALLET_NOT_FOUND"));

        Wallet sender = fromPlayer.equals(firstPlayer)
                ? firstWallet : secondWallet;

        Wallet receiver = toPlayer.equals(firstPlayer)
                ? firstWallet : secondWallet;

        // Check sender's balance
        if (sender.getBalance() < request.getAmount()) {
            throw new ApiException(
                    HttpStatus.CONFLICT, "INSUFFICIENT_FUNDS");
        }

        long senderBalance = sender.getBalance() - request.getAmount();
        long receiverBalance = receiver.getBalance() + request.getAmount();

        sender.setBalance(senderBalance);
        receiver.setBalance(receiverBalance);

        walletRepository.save(sender);
        walletRepository.save(receiver);

        // Create sender's debit ledger entry
        WalletTransaction debitTransaction = new WalletTransaction();
        debitTransaction.setWalletId(sender.getId());
        debitTransaction.setTransactionType("DEBIT");
        debitTransaction.setAmount(request.getAmount());
        debitTransaction.setBalanceAfter(senderBalance);
        debitTransaction.setReason("Transfer to " + toPlayer);
        debitTransaction.setIdempotencyKey(request.getIdempotencyKey());

        debitTransaction = transactionRepository.save(debitTransaction);

        // Create receiver's credit ledger entry
        WalletTransaction creditTransaction = new WalletTransaction();
        creditTransaction.setWalletId(receiver.getId());
        creditTransaction.setTransactionType("CREDIT");
        creditTransaction.setAmount(request.getAmount());
        creditTransaction.setBalanceAfter(receiverBalance);
        creditTransaction.setReason("Transfer from " + fromPlayer);
        creditTransaction.setIdempotencyKey(request.getIdempotencyKey());

        creditTransaction = transactionRepository.save(creditTransaction);

        // Prepare both transaction responses
        TransactionResponse debitResponse = new TransactionResponse();
        debitResponse.setId(debitTransaction.getId());
        debitResponse.setPlayerId(fromPlayer);
        debitResponse.setTransactionType("DEBIT");
        debitResponse.setAmount(request.getAmount());
        debitResponse.setBalanceAfter(senderBalance);
        debitResponse.setReason(debitTransaction.getReason());
        debitResponse.setIdempotencyKey(request.getIdempotencyKey());
        debitResponse.setCreatedAt(debitTransaction.getCreatedAt());

        TransactionResponse creditResponse = new TransactionResponse();
        creditResponse.setId(creditTransaction.getId());
        creditResponse.setPlayerId(toPlayer);
        creditResponse.setTransactionType("CREDIT");
        creditResponse.setAmount(request.getAmount());
        creditResponse.setBalanceAfter(receiverBalance);
        creditResponse.setReason(creditTransaction.getReason());
        creditResponse.setIdempotencyKey(request.getIdempotencyKey());
        creditResponse.setCreatedAt(creditTransaction.getCreatedAt());

        TransferResponse response = new TransferResponse(
                debitResponse, creditResponse);

        // Store original transfer response
        try {
            idempotency.setResponseBody(objectMapper.writeValueAsString(response));
            idempotency.setHttpStatus(HttpStatus.OK.value());
            idempotencyRepository.save(idempotency);
        } catch (Exception e) {
            throw new RuntimeException("Unable to store transfer response", e);
        }

        return response;
    }
    
    
    
    @Transactional(readOnly = true)
    public Page<TransactionResponse> getTransactions(
            String playerId, int page, int size) {

        Wallet wallet = walletRepository.findByPlayerId(playerId)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.NOT_FOUND, "WALLET_NOT_FOUND"));

        if (page < 0 || size < 1 || size > 100) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST, "INVALID_PAGINATION");
        }

        PageRequest pageable = PageRequest.of(
                page, size,
                Sort.by(Sort.Direction.DESC, "createdAt")
                        .and(Sort.by(Sort.Direction.DESC, "id")));

        return transactionRepository
                .findByWalletIdOrderByCreatedAtDescIdDesc(
                        wallet.getId(), pageable)
                .map(transaction -> {

                    TransactionResponse response = new TransactionResponse();

                    response.setId(transaction.getId());
                    response.setPlayerId(playerId);
                    response.setTransactionType(transaction.getTransactionType());
                    response.setAmount(transaction.getAmount());
                    response.setBalanceAfter(transaction.getBalanceAfter());
                    response.setReason(transaction.getReason());
                    response.setIdempotencyKey(transaction.getIdempotencyKey());
                    response.setCreatedAt(transaction.getCreatedAt());

                    return response;
                });
    }
    
    
    }
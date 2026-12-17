package com.internship.coinwallet.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.internship.coinwallet.dto.CreateWalletRequest;
import com.internship.coinwallet.dto.WalletResponse;
import com.internship.coinwallet.entity.Wallet;
import com.internship.coinwallet.entity.WalletTransaction;
import com.internship.coinwallet.repository.WalletRepository;
import org.springframework.http.HttpStatus;

import com.internship.coinwallet.dto.TransactionRequest;
import com.internship.coinwallet.exception.ApiException;
import com.internship.coinwallet.repository.WalletTransactionRepository;
import com.internship.coinwallet.repository.IdempotencyRequestRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.internship.coinwallet.entity.IdempotencyRequest;
import com.internship.coinwallet.dto.TransactionResponse;
import com.internship.coinwallet.dto.TransferRequest;
import com.internship.coinwallet.dto.TransferResponse;


@ExtendWith(MockitoExtension.class)
class WalletServiceTest {

    @Mock
    private WalletRepository walletRepository;
    
    @Mock
    private WalletTransactionRepository transactionRepository;

    @Mock
    private IdempotencyRequestRepository idempotencyRepository;

    @Mock
    private ObjectMapper objectMapper;

    @InjectMocks
    private WalletService walletService;

    @Test
    void createWalletShouldReturnZeroBalance()
    
    
    {

        CreateWalletRequest request = new CreateWalletRequest();
        request.setPlayerId("player-test");

        Wallet wallet = new Wallet();
        wallet.setPlayerId("player-test");
        wallet.setBalance(0L);

        when(walletRepository.findByPlayerId("player-test"))
                .thenReturn(java.util.Optional.of(wallet));

        WalletResponse response = walletService.createWallet(request);

        assertEquals("player-test", response.getPlayerId());
        assertEquals(0L, response.getBalance());

        verify(walletRepository).createWalletIfAbsent("player-test");
    }
    
    @Test
    void debitShouldFailWhenBalanceIsInsufficient() {

        TransactionRequest request = new TransactionRequest();
        request.setAmount(500L);
        request.setReason("Purchase");
        request.setIdempotencyKey("debit-test-001");

        IdempotencyRequest idempotency = new IdempotencyRequest();
        idempotency.setRequestHash(
                walletService.generateHash("player-test", "DEBIT", request));

        when(idempotencyRepository.findByRequestScopeAndIdempotencyKey(
                "wallet:player-test:debit", "debit-test-001"))
                .thenReturn(java.util.Optional.of(idempotency));

        Wallet wallet = new Wallet();
        wallet.setPlayerId("player-test");
        wallet.setBalance(100L);

        when(walletRepository.findByPlayerIdWithLock("player-test"))
                .thenReturn(java.util.Optional.of(wallet));

        ApiException exception = org.junit.jupiter.api.Assertions.assertThrows(
                ApiException.class,
                () -> walletService.debit("player-test", request));

        assertEquals("INSUFFICIENT_FUNDS", exception.getErrorCode());
        assertEquals(HttpStatus.CONFLICT, exception.getStatus());

        verify(walletRepository, never()).save(any(Wallet.class));
    }
    
    @Test
    void debitShouldSucceedWhenBalanceIsSufficient() throws Exception {

        TransactionRequest request = new TransactionRequest();
        request.setAmount(50L);
        request.setReason("Shopping");
        request.setIdempotencyKey("debit-test-002");

        IdempotencyRequest idempotency = new IdempotencyRequest();
        idempotency.setRequestHash(
                walletService.generateHash("player-test", "DEBIT", request));

        when(idempotencyRepository.findByRequestScopeAndIdempotencyKey(
                "wallet:player-test:debit", "debit-test-002"))
                .thenReturn(java.util.Optional.of(idempotency));

        Wallet wallet = new Wallet();
        wallet.setId(1L);
        wallet.setPlayerId("player-test");
        wallet.setBalance(100L);

        when(walletRepository.findByPlayerIdWithLock("player-test"))
                .thenReturn(java.util.Optional.of(wallet));

        WalletTransaction transaction = new WalletTransaction();
        transaction.setId(1L);

        when(transactionRepository.save(any(WalletTransaction.class)))
                .thenReturn(transaction);

        when(objectMapper.writeValueAsString(any(TransactionResponse.class)))
                .thenReturn("{}");

        TransactionResponse response =
                walletService.debit("player-test", request);

        assertEquals(50L, response.getBalanceAfter());
        assertEquals(50L, wallet.getBalance());

        verify(walletRepository).save(wallet);
        verify(transactionRepository).save(any(WalletTransaction.class));
        verify(idempotencyRepository).save(idempotency);
    }
    
    @Test
    void creditShouldIncreaseWalletBalance() throws Exception {

        TransactionRequest request = new TransactionRequest();
        request.setAmount(200L);
        request.setReason("Bonus");
        request.setIdempotencyKey("credit-test-001");

        IdempotencyRequest idempotency = new IdempotencyRequest();
        idempotency.setRequestHash(
                walletService.generateHash("player-test", "CREDIT", request));

        when(idempotencyRepository.findByRequestScopeAndIdempotencyKey(
                "wallet:player-test:credit", "credit-test-001"))
                .thenReturn(java.util.Optional.of(idempotency));

        Wallet wallet = new Wallet();
        wallet.setId(1L);
        wallet.setPlayerId("player-test");
        wallet.setBalance(100L);

        when(walletRepository.findByPlayerIdWithLock("player-test"))
                .thenReturn(java.util.Optional.of(wallet));

        WalletTransaction transaction = new WalletTransaction();
        transaction.setId(2L);

        when(transactionRepository.save(any(WalletTransaction.class)))
                .thenReturn(transaction);

        when(objectMapper.writeValueAsString(any(TransactionResponse.class)))
                .thenReturn("{}");

        TransactionResponse response =
                walletService.credit("player-test", request);

        assertEquals(300L, response.getBalanceAfter());
        assertEquals(300L, wallet.getBalance());

        verify(walletRepository).save(wallet);
        verify(transactionRepository).save(any(WalletTransaction.class));
        verify(idempotencyRepository).save(idempotency);
    }
    
    @Test
    void duplicateCreditRequestShouldReturnStoredResponse() throws Exception {

        TransactionRequest request = new TransactionRequest();
        request.setAmount(200L);
        request.setReason("Bonus");
        request.setIdempotencyKey("credit-test-001");

        String scope = "wallet:player-test:credit";

        IdempotencyRequest idempotency = new IdempotencyRequest();
        idempotency.setRequestHash(
                walletService.generateHash("player-test", "CREDIT", request));
        idempotency.setResponseBody("{}");

        when(idempotencyRepository.findByRequestScopeAndIdempotencyKey(
                scope, "credit-test-001"))
                .thenReturn(java.util.Optional.of(idempotency));

        TransactionResponse storedResponse = new TransactionResponse();
        storedResponse.setBalanceAfter(300L);

        when(objectMapper.readValue("{}", TransactionResponse.class))
                .thenReturn(storedResponse);

        TransactionResponse response =
                walletService.credit("player-test", request);

        assertEquals(300L, response.getBalanceAfter());

        verify(walletRepository, never())
                .findByPlayerIdWithLock("player-test");

        verify(transactionRepository, never())
                .save(any(WalletTransaction.class));
    }
    
    
    @Test
    void transferShouldUpdateBothWalletBalances() throws Exception {

        TransferRequest request = new TransferRequest();
        request.setFromPlayerId("player-a");
        request.setToPlayerId("player-b");
        request.setAmount(200L);
        request.setIdempotencyKey("transfer-test-001");

        IdempotencyRequest idempotency = new IdempotencyRequest();
        idempotency.setRequestHash(
                walletService.generateTransferHash(request));

        when(idempotencyRepository.findByRequestScopeAndIdempotencyKey(
                "transfer", "transfer-test-001"))
                .thenReturn(java.util.Optional.of(idempotency));

        Wallet sender = new Wallet();
        sender.setId(1L);
        sender.setPlayerId("player-a");
        sender.setBalance(500L);

        Wallet receiver = new Wallet();
        receiver.setId(2L);
        receiver.setPlayerId("player-b");
        receiver.setBalance(100L);

        when(walletRepository.findByPlayerIdWithLock("player-a"))
                .thenReturn(java.util.Optional.of(sender));

        when(walletRepository.findByPlayerIdWithLock("player-b"))
                .thenReturn(java.util.Optional.of(receiver));

        when(transactionRepository.save(any(WalletTransaction.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        when(objectMapper.writeValueAsString(any(TransferResponse.class)))
                .thenReturn("{}");

        TransferResponse response = walletService.transfer(request);

        assertEquals(300L, sender.getBalance());
        assertEquals(300L, receiver.getBalance());

        assertEquals(300L, response.getDebit().getBalanceAfter());
        assertEquals(300L, response.getCredit().getBalanceAfter());

        verify(walletRepository, times(2)).save(any(Wallet.class));
        verify(transactionRepository, times(2))
                .save(any(WalletTransaction.class));
    }
    
    
    @Test
    void transferShouldFailWhenSenderHasInsufficientBalance() {

        TransferRequest request = new TransferRequest();
        request.setFromPlayerId("player-a");
        request.setToPlayerId("player-b");
        request.setAmount(200L);
        request.setIdempotencyKey("transfer-test-002");

        IdempotencyRequest idempotency = new IdempotencyRequest();
        idempotency.setRequestHash(
                walletService.generateTransferHash(request));

        when(idempotencyRepository.findByRequestScopeAndIdempotencyKey(
                "transfer", "transfer-test-002"))
                .thenReturn(java.util.Optional.of(idempotency));

        Wallet sender = new Wallet();
        sender.setId(1L);
        sender.setPlayerId("player-a");
        sender.setBalance(100L);

        Wallet receiver = new Wallet();
        receiver.setId(2L);
        receiver.setPlayerId("player-b");
        receiver.setBalance(50L);

        when(walletRepository.findByPlayerIdWithLock("player-a"))
                .thenReturn(java.util.Optional.of(sender));

        when(walletRepository.findByPlayerIdWithLock("player-b"))
                .thenReturn(java.util.Optional.of(receiver));

        ApiException exception = org.junit.jupiter.api.Assertions.assertThrows(
                ApiException.class,
                () -> walletService.transfer(request));

        assertEquals("INSUFFICIENT_FUNDS", exception.getErrorCode());

        assertEquals(100L, sender.getBalance());
        assertEquals(50L, receiver.getBalance());

        verify(walletRepository, never()).save(any(Wallet.class));
        verify(transactionRepository, never())
                .save(any(WalletTransaction.class));
    }
    
    
    @Test
    void transferShouldFailWhenPlayerTransfersToSelf() {

        TransferRequest request = new TransferRequest();
        request.setFromPlayerId("player-a");
        request.setToPlayerId("player-a");
        request.setAmount(100L);
        request.setIdempotencyKey("transfer-test-003");

        ApiException exception = org.junit.jupiter.api.Assertions.assertThrows(
                ApiException.class,
                () -> walletService.transfer(request));

        assertEquals("SELF_TRANSFER_NOT_ALLOWED", exception.getErrorCode());
        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatus());

        verify(idempotencyRepository, never())
                .insertIfAbsent(anyString(), anyString(), anyString());
    }

    
    @Test
    void creditShouldFailWhenSameKeyIsUsedWithDifferentRequest() {

        TransactionRequest request = new TransactionRequest();
        request.setAmount(700L);
        request.setReason("Changed bonus");
        request.setIdempotencyKey("credit-test-001");

        IdempotencyRequest idempotency = new IdempotencyRequest();

        // Previously stored request has a different hash
        idempotency.setRequestHash("old-request-hash");

        when(idempotencyRepository.findByRequestScopeAndIdempotencyKey(
                "wallet:player-test:credit", "credit-test-001"))
                .thenReturn(java.util.Optional.of(idempotency));

        ApiException exception = org.junit.jupiter.api.Assertions.assertThrows(
                ApiException.class,
                () -> walletService.credit("player-test", request));

        assertEquals("IDEMPOTENCY_CONFLICT", exception.getErrorCode());
        assertEquals(HttpStatus.CONFLICT, exception.getStatus());

        verify(walletRepository, never())
                .findByPlayerIdWithLock("player-test");

        verify(transactionRepository, never())
                .save(any(WalletTransaction.class));
    }
    
    
    @Test
    void getWalletShouldThrowNotFoundWhenWalletDoesNotExist() {

        when(walletRepository.findByPlayerId("unknown-player"))
                .thenReturn(java.util.Optional.empty());

        ApiException exception = org.junit.jupiter.api.Assertions.assertThrows(
                ApiException.class,
                () -> walletService.getWallet("unknown-player"));

        assertEquals("WALLET_NOT_FOUND", exception.getErrorCode());
        assertEquals(HttpStatus.NOT_FOUND, exception.getStatus());

        verify(walletRepository).findByPlayerId("unknown-player");
    }
}
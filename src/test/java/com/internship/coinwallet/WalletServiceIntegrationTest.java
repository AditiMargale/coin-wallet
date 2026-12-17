package com.internship.coinwallet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import com.internship.coinwallet.dto.CreateWalletRequest;
import com.internship.coinwallet.dto.WalletResponse;
import com.internship.coinwallet.service.WalletService;
import com.internship.coinwallet.dto.TransactionRequest;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertTrue;

import com.internship.coinwallet.exception.ApiException;
import java.util.List;

import com.internship.coinwallet.entity.Wallet;
import com.internship.coinwallet.entity.WalletTransaction;
import com.internship.coinwallet.repository.WalletRepository;
import com.internship.coinwallet.repository.WalletTransactionRepository;
import com.internship.coinwallet.dto.TransferRequest;
import com.internship.coinwallet.dto.TransferResponse;


@SpringBootTest
@Testcontainers
class WalletServiceIntegrationTest {

@Container
static PostgreSQLContainer<?> postgres =
        new PostgreSQLContainer<>("postgres:17-alpine")
                .withDatabaseName("wallet_test")
                .withUsername("test")
                .withPassword("test");

@DynamicPropertySource
static void configureProperties(DynamicPropertyRegistry registry) {
    registry.add("spring.datasource.url", postgres::getJdbcUrl);
    registry.add("spring.datasource.username", postgres::getUsername);
    registry.add("spring.datasource.password", postgres::getPassword);
}

@Autowired
private WalletService walletService;

@Autowired
private WalletRepository walletRepository;

@Autowired
private WalletTransactionRepository transactionRepository;

@Test
void shouldCreateWalletInPostgreSQL() {

    String playerId = "test-" + UUID.randomUUID();

    CreateWalletRequest request = new CreateWalletRequest();
    request.setPlayerId(playerId);

    WalletResponse response = walletService.createWallet(request);

    assertNotNull(response);
    assertEquals(playerId, response.getPlayerId());
    assertEquals(0L, response.getBalance());

    WalletResponse savedWallet = walletService.getWallet(playerId);

    assertEquals(playerId, savedWallet.getPlayerId());
    assertEquals(0L, savedWallet.getBalance());
}

@Test
void shouldCreditAndDebitWalletInPostgreSQL() {

    String playerId = "test-" + UUID.randomUUID();

    // Create wallet
    CreateWalletRequest createRequest = new CreateWalletRequest();
    createRequest.setPlayerId(playerId);
    walletService.createWallet(createRequest);

    // Credit 500 coins
    TransactionRequest creditRequest = new TransactionRequest();
    creditRequest.setAmount(500L);
    creditRequest.setReason("Integration test credit");
    creditRequest.setIdempotencyKey("credit-" + UUID.randomUUID());

    walletService.credit(playerId, creditRequest);

    // Debit 200 coins
    TransactionRequest debitRequest = new TransactionRequest();
    debitRequest.setAmount(200L);
    debitRequest.setReason("Integration test debit");
    debitRequest.setIdempotencyKey("debit-" + UUID.randomUUID());

    walletService.debit(playerId, debitRequest);

    // Verify final balance
    WalletResponse response = walletService.getWallet(playerId);

    assertEquals(300L, response.getBalance());
}

@Test
void shouldPreventDoubleSpendingWith100ParallelDebits() throws Exception {

String playerId = "concurrent-" + UUID.randomUUID();

// Create wallet
CreateWalletRequest createRequest = new CreateWalletRequest();
createRequest.setPlayerId(playerId);
walletService.createWallet(createRequest);

// Add 500 coins
TransactionRequest creditRequest = new TransactionRequest();
creditRequest.setAmount(500L);
creditRequest.setReason("Initial balance");
creditRequest.setIdempotencyKey("initial-" + UUID.randomUUID());

walletService.credit(playerId, creditRequest);

ExecutorService executor = Executors.newFixedThreadPool(100);

CountDownLatch ready = new CountDownLatch(100);
CountDownLatch start = new CountDownLatch(1);

List<Future<Boolean>> results = new ArrayList<>();

try {
    for (int i = 0; i < 100; i++) {

        final int requestNumber = i;

        Future<Boolean> future = executor.submit(() -> {

            ready.countDown();
            start.await();

            TransactionRequest debitRequest = new TransactionRequest();
            debitRequest.setAmount(10L);
            debitRequest.setReason("Parallel debit");
            debitRequest.setIdempotencyKey(
                    "parallel-" + requestNumber
            );

            try {
                walletService.debit(playerId, debitRequest);
                return true;
            } catch (ApiException ex) {
                if ("INSUFFICIENT_FUNDS".equals(ex.getErrorCode())) {
                    return false;
                }
                throw ex;
            }
        });

        results.add(future);
    }

    assertTrue(ready.await(30, TimeUnit.SECONDS));

    // Release all requests together
    start.countDown();

    int successfulDebits = 0;
    int failedDebits = 0;

    for (Future<Boolean> result : results) {
        if (result.get(90, TimeUnit.SECONDS)) {
            successfulDebits++;
        } else {
            failedDebits++;
        }
    }

    // Verify concurrency results
    assertEquals(50, successfulDebits);
    assertEquals(50, failedDebits);

    // Final balance must be zero
    WalletResponse response = walletService.getWallet(playerId);
    assertEquals(0L, response.getBalance());

} finally {
    start.countDown();
    executor.shutdownNow();
}

}

	
@Test
void shouldMaintainLedgerConsistency() {

    String playerId = "ledger-" + UUID.randomUUID();

    // Create wallet
    CreateWalletRequest createRequest = new CreateWalletRequest();
    createRequest.setPlayerId(playerId);
    walletService.createWallet(createRequest);

    // Credit 500
    TransactionRequest creditRequest = new TransactionRequest();
    creditRequest.setAmount(500L);
    creditRequest.setReason("Ledger credit");
    creditRequest.setIdempotencyKey("credit-" + UUID.randomUUID());

    walletService.credit(playerId, creditRequest);

    // Debit 200
    TransactionRequest debitRequest = new TransactionRequest();
    debitRequest.setAmount(200L);
    debitRequest.setReason("Ledger debit");
    debitRequest.setIdempotencyKey("debit-" + UUID.randomUUID());

    walletService.debit(playerId, debitRequest);

    // Fetch wallet and its transactions
    Wallet wallet = walletRepository.findByPlayerId(playerId)
            .orElseThrow();

    List<WalletTransaction> transactions =
            transactionRepository
                    .findByWalletIdOrderByCreatedAtDescIdDesc(wallet.getId());

    // Calculate ledger balance
    long ledgerBalance = 0;

    for (WalletTransaction transaction : transactions) {

        if ("CREDIT".equals(transaction.getTransactionType())) {
            ledgerBalance += transaction.getAmount();
        } else if ("DEBIT".equals(transaction.getTransactionType())) {
            ledgerBalance -= transaction.getAmount();
        }
    }

    assertEquals(2, transactions.size());
    assertEquals(300L, wallet.getBalance());
    assertEquals(wallet.getBalance(), ledgerBalance);
}


@Test
void shouldTransferCoinsBetweenWalletsInPostgreSQL() {

    String senderId = "sender-" + UUID.randomUUID();
    String receiverId = "receiver-" + UUID.randomUUID();

    // Create sender wallet
    CreateWalletRequest senderRequest = new CreateWalletRequest();
    senderRequest.setPlayerId(senderId);
    walletService.createWallet(senderRequest);

    // Create receiver wallet
    CreateWalletRequest receiverRequest = new CreateWalletRequest();
    receiverRequest.setPlayerId(receiverId);
    walletService.createWallet(receiverRequest);

    // Credit sender with 500 coins
    TransactionRequest creditRequest = new TransactionRequest();
    creditRequest.setAmount(500L);
    creditRequest.setReason("Initial deposit");
    creditRequest.setIdempotencyKey("credit-" + UUID.randomUUID());

    walletService.credit(senderId, creditRequest);

    // Transfer 200 coins
    TransferRequest transferRequest = new TransferRequest();
    transferRequest.setFromPlayerId(senderId);
    transferRequest.setToPlayerId(receiverId);
    transferRequest.setAmount(200L);
    transferRequest.setIdempotencyKey("transfer-" + UUID.randomUUID());

    TransferResponse transferResponse =
            walletService.transfer(transferRequest);

    // Verify transfer response
    assertNotNull(transferResponse);
    assertEquals("DEBIT", transferResponse.getDebit().getTransactionType());
    assertEquals("CREDIT", transferResponse.getCredit().getTransactionType());

    // Verify both wallet balances
    assertEquals(300L, walletService.getWallet(senderId).getBalance());
    assertEquals(200L, walletService.getWallet(receiverId).getBalance());
}

}
package com.internship.coinwallet.controller;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.data.domain.Page;

import com.internship.coinwallet.dto.CreateWalletRequest;
import com.internship.coinwallet.dto.WalletResponse;
import com.internship.coinwallet.service.WalletService;

import jakarta.validation.Valid;
import com.internship.coinwallet.dto.TransactionRequest;
import com.internship.coinwallet.dto.TransactionResponse;
import jakarta.validation.Valid;
import com.internship.coinwallet.dto.TransferRequest;
import com.internship.coinwallet.dto.TransferResponse;

@RestController
@RequestMapping("/api/v1/wallets")
public class WalletController {

    private final WalletService walletService;

    public WalletController(WalletService walletService) {
        this.walletService = walletService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public WalletResponse createWallet(
            @Valid @RequestBody CreateWalletRequest request) {

        return walletService.createWallet(request);
    }

    @GetMapping("/{playerId}")
    public WalletResponse getWallet(@PathVariable String playerId) {

        return walletService.getWallet(playerId);
    }
    
    @GetMapping("/{playerId}/transactions")
    public Page<TransactionResponse> getTransactions(
            @PathVariable String playerId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {

        return walletService.getTransactions(playerId, page, size);
    }
    
    @PostMapping("/{playerId}/credit")
    public TransactionResponse credit(
            @PathVariable String playerId,
            @Valid @RequestBody TransactionRequest request) {

        return walletService.credit(playerId, request);
    }

    @PostMapping("/{playerId}/debit")
    public TransactionResponse debit(
            @PathVariable String playerId,
            @Valid @RequestBody TransactionRequest request) {

        return walletService.debit(playerId, request);
    }
    
    }
package com.internship.coinwallet.controller;

import org.springframework.web.bind.annotation.*;

import com.internship.coinwallet.dto.TransferRequest;
import com.internship.coinwallet.dto.TransferResponse;
import com.internship.coinwallet.service.WalletService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/transfers")
public class TransferController {

    private final WalletService walletService;

    public TransferController(WalletService walletService) {
        this.walletService = walletService;
    }

    @PostMapping
    public TransferResponse transfer(
            @Valid @RequestBody TransferRequest request) {

        return walletService.transfer(request);
    }
}
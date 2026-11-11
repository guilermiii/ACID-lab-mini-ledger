package com.miniledger.controller;

import com.miniledger.dto.CreateWalletRequest;
import com.miniledger.dto.DepositRequest;
import com.miniledger.dto.StatementResponse;
import com.miniledger.dto.WalletResponse;
import com.miniledger.service.DepositService;
import com.miniledger.service.StatementService;
import com.miniledger.service.WalletService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/wallets")
public class WalletController {

    private final WalletService walletService;
    private final DepositService depositService;
    private final StatementService statementService;

    public WalletController(WalletService walletService,
                            DepositService depositService,
                            StatementService statementService) {
        this.walletService = walletService;
        this.depositService = depositService;
        this.statementService = statementService;
    }

    @PostMapping
    public ResponseEntity<WalletResponse> createWallet(@Valid @RequestBody CreateWalletRequest request) {
        WalletResponse response = walletService.createWallet(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping("/{id}")
    public ResponseEntity<WalletResponse> getWallet(@PathVariable UUID id) {
        WalletResponse response = walletService.getWalletById(id);
        return ResponseEntity.ok(response);
    }

    @PostMapping("/{id}/deposits")
    public ResponseEntity<WalletResponse> deposit(@PathVariable UUID id, @Valid @RequestBody DepositRequest request) {
        WalletResponse response = depositService.deposit(id, request.amount());
        return ResponseEntity.ok(response);
    }

    @GetMapping("/{id}/statement")
    public ResponseEntity<StatementResponse> getStatement(
            @PathVariable UUID id,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int limit) {
        StatementResponse response = statementService.getStatement(id, page, limit);
        return ResponseEntity.ok(response);
    }
}

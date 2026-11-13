package com.miniledger.service;

import com.miniledger.dto.WalletResponse;
import com.miniledger.entity.*;
import com.miniledger.exception.WalletNotFoundException;
import com.miniledger.repository.LedgerEntryRepository;
import com.miniledger.repository.TransactionRepository;
import com.miniledger.repository.WalletRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class DepositService {

    private final WalletRepository walletRepository;
    private final TransactionRepository transactionRepository;
    private final LedgerEntryRepository ledgerEntryRepository;

    public DepositService(WalletRepository walletRepository,
                          TransactionRepository transactionRepository,
                          LedgerEntryRepository ledgerEntryRepository) {
        this.walletRepository = walletRepository;
        this.transactionRepository = transactionRepository;
        this.ledgerEntryRepository = ledgerEntryRepository;
    }

    @Transactional
    public WalletResponse deposit(UUID walletId, long amount) {
        if (amount <= 0) {
            throw new IllegalArgumentException("Valor do aporte deve ser estritamente maior que zero");
        }

        Wallet userWallet = walletRepository.findByIdForUpdate(walletId)
                .orElseThrow(() -> new WalletNotFoundException(walletId));

        Wallet systemReserve = walletRepository.findByIdForUpdate(Wallet.SYSTEM_RESERVE_ID)
                .orElseThrow(() -> new IllegalStateException("Conta técnica SYSTEM_RESERVE não encontrada no sistema"));

        systemReserve.debit(amount);
        userWallet.credit(amount);

        Transaction transaction = new Transaction(null, "DEPOSIT", "Aporte primário de liquidez");
        Transaction savedTx = transactionRepository.save(transaction);

        LedgerEntry debitEntry = new LedgerEntry(
                null,
                savedTx.getId(),
                Wallet.SYSTEM_RESERVE_ID,
                EntryType.DEBIT,
                amount,
                userWallet.getId()
        );

        LedgerEntry creditEntry = new LedgerEntry(
                null,
                savedTx.getId(),
                userWallet.getId(),
                EntryType.CREDIT,
                amount,
                Wallet.SYSTEM_RESERVE_ID
        );

        ledgerEntryRepository.saveAll(List.of(debitEntry, creditEntry));

        return WalletResponse.from(userWallet);
    }
}

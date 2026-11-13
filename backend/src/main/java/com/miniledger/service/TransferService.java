package com.miniledger.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.miniledger.dto.TransferRequest;
import com.miniledger.dto.TransferResponse;
import com.miniledger.entity.*;
import com.miniledger.exception.IdempotencyConflictException;
import com.miniledger.exception.InvalidTransferException;
import com.miniledger.exception.WalletNotFoundException;
import com.miniledger.repository.IdempotencyRepository;
import com.miniledger.repository.LedgerEntryRepository;
import com.miniledger.repository.TransactionRepository;
import com.miniledger.repository.WalletRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
public class TransferService {

    private final WalletRepository walletRepository;
    private final TransactionRepository transactionRepository;
    private final LedgerEntryRepository ledgerEntryRepository;
    private final IdempotencyRepository idempotencyRepository;
    private final ObjectMapper objectMapper;

    public TransferService(WalletRepository walletRepository,
                           TransactionRepository transactionRepository,
                           LedgerEntryRepository ledgerEntryRepository,
                           IdempotencyRepository idempotencyRepository,
                           ObjectMapper objectMapper) {
        this.walletRepository = walletRepository;
        this.transactionRepository = transactionRepository;
        this.ledgerEntryRepository = ledgerEntryRepository;
        this.idempotencyRepository = idempotencyRepository;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public TransferResponse transfer(String idempotencyKey, TransferRequest request) {
        // Validações básicas da transferência
        if (request.sourceWalletId().equals(request.targetWalletId())) {
            throw new InvalidTransferException("Carteira de origem e destino não podem ser a mesma carteira");
        }
        if (request.amount() == null || request.amount() <= 0) {
            throw new InvalidTransferException("Valor da transferência deve ser estritamente maior que zero");
        }

        // Validação e cache de Idempotência
        if (idempotencyKey != null && !idempotencyKey.isBlank()) {
            Optional<IdempotencyRecord> existingRecord = idempotencyRepository.findById(idempotencyKey);
            if (existingRecord.isPresent()) {
                IdempotencyRecord record = existingRecord.get();
                if (record.getStatus() == IdempotencyStatus.COMPLETED) {
                    try {
                        return objectMapper.readValue(record.getResponseBody(), TransferResponse.class);
                    } catch (JsonProcessingException e) {
                        throw new IllegalStateException("Falha ao desserializar resposta em cache de idempotência", e);
                    }
                }
                if (record.getStatus() == IdempotencyStatus.PROCESSING) {
                    throw new IdempotencyConflictException(idempotencyKey);
                }
            }
        }

        // Prevenção de Deadlock (RNF01): Ordenação determinística na aquisição de locks
        UUID firstId = request.sourceWalletId().compareTo(request.targetWalletId()) < 0
                ? request.sourceWalletId()
                : request.targetWalletId();
        UUID secondId = request.sourceWalletId().compareTo(request.targetWalletId()) < 0
                ? request.targetWalletId()
                : request.sourceWalletId();

        Wallet firstWallet = walletRepository.findByIdForUpdate(firstId)
                .orElseThrow(() -> new WalletNotFoundException(firstId));
        Wallet secondWallet = walletRepository.findByIdForUpdate(secondId)
                .orElseThrow(() -> new WalletNotFoundException(secondId));

        Wallet sourceWallet = request.sourceWalletId().equals(firstWallet.getId()) ? firstWallet : secondWallet;
        Wallet targetWallet = request.targetWalletId().equals(firstWallet.getId()) ? firstWallet : secondWallet;

        // Execução contábil (debit lança InsufficientFundsException caso saldo seja insuficiente)
        sourceWallet.debit(request.amount());
        targetWallet.credit(request.amount());

        Transaction tx = new Transaction(null, "TRANSFER", "Transferência P2P entre carteiras");
        Transaction savedTx = transactionRepository.save(tx);

        LedgerEntry debitEntry = new LedgerEntry(
                null,
                savedTx.getId(),
                sourceWallet.getId(),
                EntryType.DEBIT,
                request.amount(),
                targetWallet.getId()
        );

        LedgerEntry creditEntry = new LedgerEntry(
                null,
                savedTx.getId(),
                targetWallet.getId(),
                EntryType.CREDIT,
                request.amount(),
                sourceWallet.getId()
        );

        ledgerEntryRepository.saveAll(List.of(debitEntry, creditEntry));

        Instant txCreatedAt = savedTx.getCreatedAt() != null ? savedTx.getCreatedAt() : Instant.now();
        TransferResponse response = new TransferResponse(
                savedTx.getId(),
                sourceWallet.getId(),
                targetWallet.getId(),
                request.amount(),
                "SUCCESS",
                txCreatedAt
        );

        // Registro atômico de Idempotência concluída
        if (idempotencyKey != null && !idempotencyKey.isBlank()) {
            try {
                String responseJson = objectMapper.writeValueAsString(response);
                IdempotencyRecord record = new IdempotencyRecord(idempotencyKey, String.valueOf(request.hashCode()), IdempotencyStatus.COMPLETED);
                record.setStatusCode(200);
                record.setResponseBody(responseJson);
                idempotencyRepository.save(record);
            } catch (JsonProcessingException e) {
                throw new IllegalStateException("Falha ao serializar payload de idempotência", e);
            }
        }

        return response;
    }
}

package com.miniledger.service;

import com.miniledger.dto.LedgerEntryResponse;
import com.miniledger.dto.StatementResponse;
import com.miniledger.entity.LedgerEntry;
import com.miniledger.exception.WalletNotFoundException;
import com.miniledger.repository.LedgerEntryRepository;
import com.miniledger.repository.WalletRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class StatementService {

    private final WalletRepository walletRepository;
    private final LedgerEntryRepository ledgerEntryRepository;

    public StatementService(WalletRepository walletRepository, LedgerEntryRepository ledgerEntryRepository) {
        this.walletRepository = walletRepository;
        this.ledgerEntryRepository = ledgerEntryRepository;
    }

    @Transactional(readOnly = true)
    public StatementResponse getStatement(UUID walletId, int page, int limit) {
        if (!walletRepository.existsById(walletId)) {
            throw new WalletNotFoundException(walletId);
        }

        int normalizedPage = Math.max(0, page);
        int normalizedLimit = limit > 0 ? Math.min(limit, 100) : 20;

        Long consolidatedBalance = ledgerEntryRepository.calculateConsolidatedBalance(walletId);
        if (consolidatedBalance == null) {
            consolidatedBalance = 0L;
        }

        Pageable pageable = PageRequest.of(normalizedPage, normalizedLimit);
        Page<LedgerEntry> entriesPage = ledgerEntryRepository.findByWalletIdOrderByCreatedAtDesc(walletId, pageable);

        List<LedgerEntryResponse> entryResponses = entriesPage.getContent()
                .stream()
                .map(LedgerEntryResponse::from)
                .toList();

        return new StatementResponse(
                walletId,
                consolidatedBalance,
                normalizedPage,
                normalizedLimit,
                entriesPage.getTotalElements(),
                entriesPage.getTotalPages(),
                entryResponses
        );
    }
}

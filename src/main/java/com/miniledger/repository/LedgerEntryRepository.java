package com.miniledger.repository;

import com.miniledger.entity.LedgerEntry;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface LedgerEntryRepository extends JpaRepository<LedgerEntry, UUID> {

    Page<LedgerEntry> findByWalletIdOrderByCreatedAtDesc(UUID walletId, Pageable pageable);

    List<LedgerEntry> findByTransactionId(UUID transactionId);

    @Query("SELECT COALESCE(SUM(CASE WHEN e.type = com.miniledger.entity.EntryType.CREDIT THEN e.amount ELSE -e.amount END), 0) " +
           "FROM LedgerEntry e WHERE e.walletId = :walletId")
    Long calculateConsolidatedBalance(@Param("walletId") UUID walletId);
}

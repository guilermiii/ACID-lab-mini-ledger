package com.miniledger.service;

import com.miniledger.dto.StatementResponse;
import com.miniledger.entity.EntryType;
import com.miniledger.entity.LedgerEntry;
import com.miniledger.exception.WalletNotFoundException;
import com.miniledger.repository.LedgerEntryRepository;
import com.miniledger.repository.WalletRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class StatementServiceTest {

    @Mock
    private WalletRepository walletRepository;

    @Mock
    private LedgerEntryRepository ledgerEntryRepository;

    @InjectMocks
    private StatementService statementService;

    @Test
    @DisplayName("Deve retornar extrato paginado e saldo consolidado correspondente à soma contábil dos lançamentos")
    void shouldReturnPaginatedStatementAndConsolidatedBalanceSuccessfully() {
        UUID walletId = UUID.randomUUID();
        UUID txId1 = UUID.randomUUID();
        UUID txId2 = UUID.randomUUID();
        UUID counterpartId = UUID.randomUUID();

        LedgerEntry entry1 = new LedgerEntry(UUID.randomUUID(), txId1, walletId, EntryType.CREDIT, 10000L, counterpartId);
        entry1.setCreatedAt(Instant.now().minusSeconds(60));

        LedgerEntry entry2 = new LedgerEntry(UUID.randomUUID(), txId2, walletId, EntryType.DEBIT, 2500L, counterpartId);
        entry2.setCreatedAt(Instant.now());

        when(walletRepository.existsById(walletId)).thenReturn(true);
        when(ledgerEntryRepository.calculateConsolidatedBalance(walletId)).thenReturn(7500L);
        when(ledgerEntryRepository.findByWalletIdOrderByCreatedAtDesc(eq(walletId), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(entry2, entry1), PageRequest.of(0, 20), 2));

        StatementResponse response = statementService.getStatement(walletId, 0, 20);

        assertThat(response).isNotNull();
        assertThat(response.walletId()).isEqualTo(walletId);
        assertThat(response.consolidatedBalance()).isEqualTo(7500L);
        assertThat(response.entries()).hasSize(2);
        assertThat(response.page()).isEqualTo(0);
        assertThat(response.limit()).isEqualTo(20);
        assertThat(response.totalElements()).isEqualTo(2);

        verify(walletRepository, times(1)).existsById(walletId);
        verify(ledgerEntryRepository, times(1)).calculateConsolidatedBalance(walletId);
        verify(ledgerEntryRepository, times(1)).findByWalletIdOrderByCreatedAtDesc(eq(walletId), any(Pageable.class));
    }

    @Test
    @DisplayName("Deve lançar WalletNotFoundException ao consultar extrato de carteira inexistente")
    void shouldFailWhenWalletNotFound() {
        UUID walletId = UUID.randomUUID();

        when(walletRepository.existsById(walletId)).thenReturn(false);

        assertThatThrownBy(() -> statementService.getStatement(walletId, 0, 20))
                .isInstanceOf(WalletNotFoundException.class)
                .hasMessageContaining(walletId.toString());

        verify(walletRepository, times(1)).existsById(walletId);
        verify(ledgerEntryRepository, never()).calculateConsolidatedBalance(any());
        verify(ledgerEntryRepository, never()).findByWalletIdOrderByCreatedAtDesc(any(), any());
    }
}

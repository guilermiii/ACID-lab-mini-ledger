package com.miniledger.service;

import com.miniledger.dto.WalletResponse;
import com.miniledger.entity.*;
import com.miniledger.exception.WalletNotFoundException;
import com.miniledger.repository.LedgerEntryRepository;
import com.miniledger.repository.TransactionRepository;
import com.miniledger.repository.WalletRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DepositServiceTest {

    @Mock
    private WalletRepository walletRepository;

    @Mock
    private TransactionRepository transactionRepository;

    @Mock
    private LedgerEntryRepository ledgerEntryRepository;

    @InjectMocks
    private DepositService depositService;

    @Captor
    private ArgumentCaptor<List<LedgerEntry>> ledgerEntriesCaptor;

    @Captor
    private ArgumentCaptor<Transaction> transactionCaptor;

    @Test
    @DisplayName("Deve efetuar depósito primário com sucesso aplicando partidas dobradas rigorosamente zero")
    void shouldDepositFundsSuccessfullyWithDoubleEntry() {
        UUID userWalletId = UUID.randomUUID();
        Wallet userWallet = new Wallet(userWalletId, "user_123", "BRL", WalletStatus.ACTIVE, 0L);
        userWallet.setCreatedAt(Instant.now());

        Wallet systemReserve = new Wallet(Wallet.SYSTEM_RESERVE_ID, "SYSTEM", "BRL", WalletStatus.ACTIVE, 0L);
        systemReserve.setCreatedAt(Instant.now());

        when(walletRepository.findByIdForUpdate(userWalletId)).thenReturn(Optional.of(userWallet));
        when(walletRepository.findByIdForUpdate(Wallet.SYSTEM_RESERVE_ID)).thenReturn(Optional.of(systemReserve));
        when(transactionRepository.save(any(Transaction.class))).thenAnswer(i -> {
            Transaction tx = i.getArgument(0);
            tx.setId(UUID.randomUUID());
            return tx;
        });

        long depositAmount = 5000L; // R$ 50,00
        WalletResponse response = depositService.deposit(userWalletId, depositAmount);

        // Verificações de saldo
        assertThat(response.balance()).isEqualTo(5000L);
        assertThat(userWallet.getBalance()).isEqualTo(5000L);
        assertThat(systemReserve.getBalance()).isEqualTo(-5000L);

        // Verificação da transação contábil
        verify(transactionRepository, times(1)).save(transactionCaptor.capture());
        Transaction savedTx = transactionCaptor.getValue();
        assertThat(savedTx.getType()).isEqualTo("DEPOSIT");

        // Verificação das partidas dobradas (Double-Entry)
        verify(ledgerEntryRepository, times(1)).saveAll(ledgerEntriesCaptor.capture());
        List<LedgerEntry> entries = ledgerEntriesCaptor.getValue();
        assertThat(entries).hasSize(2);

        LedgerEntry debitEntry = entries.stream().filter(e -> e.getType() == EntryType.DEBIT).findFirst().orElseThrow();
        LedgerEntry creditEntry = entries.stream().filter(e -> e.getType() == EntryType.CREDIT).findFirst().orElseThrow();

        assertThat(debitEntry.getWalletId()).isEqualTo(Wallet.SYSTEM_RESERVE_ID);
        assertThat(debitEntry.getCounterpartWalletId()).isEqualTo(userWalletId);
        assertThat(debitEntry.getAmount()).isEqualTo(5000L);

        assertThat(creditEntry.getWalletId()).isEqualTo(userWalletId);
        assertThat(creditEntry.getCounterpartWalletId()).isEqualTo(Wallet.SYSTEM_RESERVE_ID);
        assertThat(creditEntry.getAmount()).isEqualTo(5000L);

        // Soma algébrica dos lançamentos rigorosamente ZERO
        long algebraicSum = (-debitEntry.getAmount()) + creditEntry.getAmount();
        assertThat(algebraicSum).isZero();
    }

    @Test
    @DisplayName("Deve lançar IllegalArgumentException quando o valor do depósito for zero ou negativo")
    void shouldFailWhenDepositAmountIsZeroOrNegative() {
        UUID userWalletId = UUID.randomUUID();

        assertThatThrownBy(() -> depositService.deposit(userWalletId, 0L))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("maior que zero");

        assertThatThrownBy(() -> depositService.deposit(userWalletId, -100L))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("maior que zero");

        verifyNoInteractions(walletRepository, transactionRepository, ledgerEntryRepository);
    }

    @Test
    @DisplayName("Deve lançar WalletNotFoundException quando a carteira de destino não existir")
    void shouldFailWhenTargetWalletNotFound() {
        UUID nonExistentId = UUID.randomUUID();

        when(walletRepository.findByIdForUpdate(nonExistentId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> depositService.deposit(nonExistentId, 1000L))
                .isInstanceOf(WalletNotFoundException.class)
                .hasMessageContaining(nonExistentId.toString());

        verify(transactionRepository, never()).save(any());
        verify(ledgerEntryRepository, never()).saveAll(any());
    }

    @Test
    @DisplayName("Deve lançar IllegalStateException quando a carteira SYSTEM_RESERVE não for encontrada")
    void shouldFailWhenSystemReserveNotFound() {
        UUID userWalletId = UUID.randomUUID();
        Wallet userWallet = new Wallet(userWalletId, "user_123", "BRL", WalletStatus.ACTIVE, 0L);

        when(walletRepository.findByIdForUpdate(userWalletId)).thenReturn(Optional.of(userWallet));
        when(walletRepository.findByIdForUpdate(Wallet.SYSTEM_RESERVE_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> depositService.deposit(userWalletId, 1000L))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("SYSTEM_RESERVE");

        verify(transactionRepository, never()).save(any());
        verify(ledgerEntryRepository, never()).saveAll(any());
    }
}

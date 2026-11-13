package com.miniledger.concurrency;

import com.miniledger.dto.TransferRequest;
import com.miniledger.dto.TransferResponse;
import com.miniledger.entity.EntryType;
import com.miniledger.entity.LedgerEntry;
import com.miniledger.entity.Wallet;
import com.miniledger.entity.WalletStatus;
import com.miniledger.exception.InsufficientFundsException;
import com.miniledger.repository.LedgerEntryRepository;
import com.miniledger.repository.WalletRepository;
import com.miniledger.service.TransferService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class DoubleSpendingConcurrencyTest {

    @Autowired
    private TransferService transferService;

    @Autowired
    private WalletRepository walletRepository;

    @Autowired
    private LedgerEntryRepository ledgerEntryRepository;

    @Test
    @DisplayName("Cenário 1 PRD: 10 requisições simultâneas de R$ 50,00 com saldo de R$ 100,00 -> exatamente 2 sucessos e 8 falhas por saldo insuficiente")
    void testDoubleSpendingPreventionUnderHighConcurrency() throws Exception {
        // Condição inicial: Carteira A possui 10.000 centavos (R$ 100,00), Carteira B possui 0
        UUID walletAId = UUID.randomUUID();
        UUID walletBId = UUID.randomUUID();

        Wallet walletA = new Wallet(walletAId, "user_A", "BRL", WalletStatus.ACTIVE, 10000L);
        Wallet walletB = new Wallet(walletBId, "user_B", "BRL", WalletStatus.ACTIVE, 0L);

        walletRepository.save(walletA);
        walletRepository.save(walletB);

        int totalThreads = 10;
        long transferAmount = 5000L; // R$ 50,00

        ExecutorService executor = Executors.newFixedThreadPool(totalThreads);
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch doneLatch = new CountDownLatch(totalThreads);

        AtomicInteger successCount = new AtomicInteger(0);
        AtomicInteger insufficientFundsCount = new AtomicInteger(0);
        List<Throwable> otherErrors = new CopyOnWriteArrayList<>();

        for (int i = 0; i < totalThreads; i++) {
            final String idempotencyKey = UUID.randomUUID().toString();
            executor.submit(() -> {
                try {
                    startLatch.await(); // Aguarda todas as threads estarem prontas para disparo simultâneo
                    TransferRequest request = new TransferRequest(walletAId, walletBId, transferAmount);
                    TransferResponse response = transferService.transfer(idempotencyKey, request);
                    if ("SUCCESS".equals(response.status())) {
                        successCount.incrementAndGet();
                    }
                } catch (InsufficientFundsException e) {
                    insufficientFundsCount.incrementAndGet();
                } catch (Throwable t) {
                    otherErrors.add(t);
                } finally {
                    doneLatch.countDown();
                }
            });
        }

        startLatch.countDown(); // Dispara as 10 threads concorrentemente
        boolean completed = doneLatch.await(10, TimeUnit.SECONDS);
        executor.shutdown();

        assertThat(completed).isTrue();
        assertThat(otherErrors).isEmpty();

        // Critérios de Aceite do PRD:
        // 1. Exatamente 2 requisições retornam sucesso
        assertThat(successCount.get()).isEqualTo(2);

        // 2. 8 requisições retornam erro de negócio (Saldo Insuficiente)
        assertThat(insufficientFundsCount.get()).isEqualTo(8);

        // 3. Saldo final da Carteira A: R$ 0,00 (0 centavos)
        Wallet finalWalletA = walletRepository.findById(walletAId).orElseThrow();
        assertThat(finalWalletA.getBalance()).isEqualTo(0L);

        // 4. Saldo final da Carteira B: R$ 100,00 (10.000 centavos)
        Wallet finalWalletB = walletRepository.findById(walletBId).orElseThrow();
        assertThat(finalWalletB.getBalance()).isEqualTo(10000L);

        // 5. Soma total das transações no Ledger permanece rigorosamente zero
        List<LedgerEntry> entries = ledgerEntryRepository.findAll();
        long algebraicSum = 0;
        for (LedgerEntry entry : entries) {
            if (entry.getWalletId().equals(walletAId) || entry.getWalletId().equals(walletBId)) {
                if (entry.getType() == EntryType.CREDIT) {
                    algebraicSum += entry.getAmount();
                } else {
                    algebraicSum -= entry.getAmount();
                }
            }
        }
        assertThat(algebraicSum).isZero();
    }
}

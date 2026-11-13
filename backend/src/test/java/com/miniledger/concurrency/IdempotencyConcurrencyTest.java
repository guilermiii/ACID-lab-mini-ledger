package com.miniledger.concurrency;

import com.miniledger.dto.TransferRequest;
import com.miniledger.dto.TransferResponse;
import com.miniledger.entity.EntryType;
import com.miniledger.entity.LedgerEntry;
import com.miniledger.entity.Wallet;
import com.miniledger.entity.WalletStatus;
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

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class IdempotencyConcurrencyTest {

    @Autowired
    private TransferService transferService;

    @Autowired
    private WalletRepository walletRepository;

    @Autowired
    private LedgerEntryRepository ledgerEntryRepository;

    @Test
    @DisplayName("Cenário 2 PRD: 5 chamadas consecutivas com a mesma Idempotency-Key -> 1 única transação gerada e 5 respostas idênticas")
    void testIdempotencyResilienceWithIdenticalPayloads() {
        UUID walletAId = UUID.randomUUID();
        UUID walletBId = UUID.randomUUID();

        Wallet walletA = new Wallet(walletAId, "user_idempotent_A", "BRL", WalletStatus.ACTIVE, 10000L); // R$ 100,00
        Wallet walletB = new Wallet(walletBId, "user_idempotent_B", "BRL", WalletStatus.ACTIVE, 0L);

        walletRepository.save(walletA);
        walletRepository.save(walletB);

        String idempotencyKey = "abc-123";
        TransferRequest request = new TransferRequest(walletAId, walletBId, 3000L); // R$ 30,00

        List<TransferResponse> responses = new ArrayList<>();

        // Executa 5 chamadas consecutivas simulando retentativas de rede de cliente HTTP
        for (int i = 0; i < 5; i++) {
            TransferResponse response = transferService.transfer(idempotencyKey, request);
            responses.add(response);
        }

        // Critérios de Aceite do PRD:
        // 1. Todas as 5 respostas retornam o mesmo transaction_id e payload idêntico
        UUID firstTxId = responses.get(0).transactionId();
        assertThat(firstTxId).isNotNull();
        for (TransferResponse resp : responses) {
            assertThat(resp.transactionId()).isEqualTo(firstTxId);
            assertThat(resp.sourceWalletId()).isEqualTo(walletAId);
            assertThat(resp.targetWalletId()).isEqualTo(walletBId);
            assertThat(resp.amount()).isEqualTo(3000L);
            assertThat(resp.status()).isEqualTo("SUCCESS");
        }

        // 2. O saldo é decrementado apenas uma vez (de 10.000 para 7.000)
        Wallet finalWalletA = walletRepository.findById(walletAId).orElseThrow();
        assertThat(finalWalletA.getBalance()).isEqualTo(7000L);

        Wallet finalWalletB = walletRepository.findById(walletBId).orElseThrow();
        assertThat(finalWalletB.getBalance()).isEqualTo(3000L);

        // 3. Apenas um débito e um crédito são registrados no banco de dados para esta transação
        List<LedgerEntry> entries = ledgerEntryRepository.findByTransactionId(firstTxId);
        assertThat(entries).hasSize(2);

        long debitCount = entries.stream().filter(e -> e.getType() == EntryType.DEBIT).count();
        long creditCount = entries.stream().filter(e -> e.getType() == EntryType.CREDIT).count();
        assertThat(debitCount).isEqualTo(1);
        assertThat(creditCount).isEqualTo(1);
    }
}

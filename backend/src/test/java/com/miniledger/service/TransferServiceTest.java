package com.miniledger.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.miniledger.dto.TransferRequest;
import com.miniledger.dto.TransferResponse;
import com.miniledger.entity.*;
import com.miniledger.exception.IdempotencyConflictException;
import com.miniledger.exception.InsufficientFundsException;
import com.miniledger.exception.InvalidTransferException;
import com.miniledger.repository.IdempotencyRepository;
import com.miniledger.repository.LedgerEntryRepository;
import com.miniledger.repository.TransactionRepository;
import com.miniledger.repository.WalletRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InOrder;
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
class TransferServiceTest {

    @Mock
    private WalletRepository walletRepository;

    @Mock
    private TransactionRepository transactionRepository;

    @Mock
    private LedgerEntryRepository ledgerEntryRepository;

    @Mock
    private IdempotencyRepository idempotencyRepository;

    private ObjectMapper objectMapper;

    private TransferService transferService;

    @Captor
    private ArgumentCaptor<List<LedgerEntry>> ledgerEntriesCaptor;

    @Captor
    private ArgumentCaptor<IdempotencyRecord> idempotencyCaptor;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper().findAndRegisterModules();
        transferService = new TransferService(
                walletRepository,
                transactionRepository,
                ledgerEntryRepository,
                idempotencyRepository,
                objectMapper
        );
    }

    @Test
    @DisplayName("Deve transferir fundos com sucesso ordenando os bloqueios (prevenção de deadlock) e garantindo partidas dobradas")
    void shouldTransferFundsSuccessfullyWithOrderedLocksAndDoubleEntry() {
        // IDs propositalmente criados para garantir ordenação source > target
        UUID targetId = UUID.fromString("11111111-1111-1111-1111-111111111111");
        UUID sourceId = UUID.fromString("22222222-2222-2222-2222-222222222222");

        Wallet sourceWallet = new Wallet(sourceId, "user_A", "BRL", WalletStatus.ACTIVE, 10000L);
        Wallet targetWallet = new Wallet(targetId, "user_B", "BRL", WalletStatus.ACTIVE, 2000L);

        String idempotencyKey = UUID.randomUUID().toString();
        TransferRequest request = new TransferRequest(sourceId, targetId, 5000L);

        when(idempotencyRepository.findById(idempotencyKey)).thenReturn(Optional.empty());
        when(walletRepository.findByIdForUpdate(targetId)).thenReturn(Optional.of(targetWallet));
        when(walletRepository.findByIdForUpdate(sourceId)).thenReturn(Optional.of(sourceWallet));
        when(transactionRepository.save(any(Transaction.class))).thenAnswer(i -> {
            Transaction tx = i.getArgument(0);
            tx.setId(UUID.randomUUID());
            return tx;
        });

        TransferResponse response = transferService.transfer(idempotencyKey, request);

        // Validação da resposta
        assertThat(response).isNotNull();
        assertThat(response.sourceWalletId()).isEqualTo(sourceId);
        assertThat(response.targetWalletId()).isEqualTo(targetId);
        assertThat(response.amount()).isEqualTo(5000L);
        assertThat(response.status()).isEqualTo("SUCCESS");

        // Validação de saldos
        assertThat(sourceWallet.getBalance()).isEqualTo(5000L);
        assertThat(targetWallet.getBalance()).isEqualTo(7000L);

        // Validação estrita da ORDEM de locks para prevenção de deadlocks (RNF01)
        // Mesmo a requisição sendo de source (2222) para target (1111), o lock no 1111 deve vir PRIMEIRO
        InOrder inOrder = inOrder(walletRepository);
        inOrder.verify(walletRepository).findByIdForUpdate(targetId);
        inOrder.verify(walletRepository).findByIdForUpdate(sourceId);

        // Validação contábil das partidas dobradas (soma algébrica = 0)
        verify(ledgerEntryRepository).saveAll(ledgerEntriesCaptor.capture());
        List<LedgerEntry> entries = ledgerEntriesCaptor.getValue();
        assertThat(entries).hasSize(2);

        LedgerEntry debitEntry = entries.stream().filter(e -> e.getType() == EntryType.DEBIT).findFirst().orElseThrow();
        LedgerEntry creditEntry = entries.stream().filter(e -> e.getType() == EntryType.CREDIT).findFirst().orElseThrow();

        assertThat(debitEntry.getWalletId()).isEqualTo(sourceId);
        assertThat(debitEntry.getCounterpartWalletId()).isEqualTo(targetId);
        assertThat(debitEntry.getAmount()).isEqualTo(5000L);

        assertThat(creditEntry.getWalletId()).isEqualTo(targetId);
        assertThat(creditEntry.getCounterpartWalletId()).isEqualTo(sourceId);
        assertThat(creditEntry.getAmount()).isEqualTo(5000L);

        long algebraicSum = (-debitEntry.getAmount()) + creditEntry.getAmount();
        assertThat(algebraicSum).isZero();

        // Validação de registro de idempotência salvo como COMPLETED
        verify(idempotencyRepository).save(idempotencyCaptor.capture());
        IdempotencyRecord savedRecord = idempotencyCaptor.getValue();
        assertThat(savedRecord.getKey()).isEqualTo(idempotencyKey);
        assertThat(savedRecord.getStatus()).isEqualTo(IdempotencyStatus.COMPLETED);
        assertThat(savedRecord.getStatusCode()).isEqualTo(200);
        assertThat(savedRecord.getResponseBody()).contains("\"status\":\"SUCCESS\"");
    }

    @Test
    @DisplayName("Deve lançar InvalidTransferException quando origem e destino forem a mesma carteira")
    void shouldFailWhenSourceAndTargetAreSame() {
        UUID walletId = UUID.randomUUID();
        TransferRequest request = new TransferRequest(walletId, walletId, 1000L);

        assertThatThrownBy(() -> transferService.transfer("key-1", request))
                .isInstanceOf(InvalidTransferException.class)
                .hasMessageContaining("mesma carteira");

        verifyNoInteractions(walletRepository, transactionRepository, ledgerEntryRepository);
    }

    @Test
    @DisplayName("Deve lançar InvalidTransferException quando o valor da transferência for <= 0")
    void shouldFailWhenAmountIsZeroOrNegative() {
        UUID sourceId = UUID.randomUUID();
        UUID targetId = UUID.randomUUID();
        TransferRequest request = new TransferRequest(sourceId, targetId, 0L);

        assertThatThrownBy(() -> transferService.transfer("key-2", request))
                .isInstanceOf(InvalidTransferException.class)
                .hasMessageContaining("maior que zero");

        verifyNoInteractions(walletRepository, transactionRepository, ledgerEntryRepository);
    }

    @Test
    @DisplayName("Deve lançar InsufficientFundsException quando a carteira de origem não tiver saldo suficiente")
    void shouldFailWhenInsufficientFunds() {
        UUID sourceId = UUID.fromString("11111111-1111-1111-1111-111111111111");
        UUID targetId = UUID.fromString("22222222-2222-2222-2222-222222222222");

        Wallet sourceWallet = new Wallet(sourceId, "user_A", "BRL", WalletStatus.ACTIVE, 3000L);
        Wallet targetWallet = new Wallet(targetId, "user_B", "BRL", WalletStatus.ACTIVE, 0L);

        TransferRequest request = new TransferRequest(sourceId, targetId, 5000L);

        when(idempotencyRepository.findById("key-3")).thenReturn(Optional.empty());
        when(walletRepository.findByIdForUpdate(sourceId)).thenReturn(Optional.of(sourceWallet));
        when(walletRepository.findByIdForUpdate(targetId)).thenReturn(Optional.of(targetWallet));

        assertThatThrownBy(() -> transferService.transfer("key-3", request))
                .isInstanceOf(InsufficientFundsException.class);

        assertThat(sourceWallet.getBalance()).isEqualTo(3000L);
        assertThat(targetWallet.getBalance()).isEqualTo(0L);

        verify(transactionRepository, never()).save(any());
        verify(ledgerEntryRepository, never()).saveAll(any());
    }

    @Test
    @DisplayName("Deve retornar payload em cache sem reprocessar quando a chave de idempotência já foi concluída")
    void shouldReturnCachedResponseWhenIdempotencyKeyAlreadyCompleted() throws Exception {
        String key = "completed-key-123";
        UUID txId = UUID.randomUUID();
        UUID sourceId = UUID.randomUUID();
        UUID targetId = UUID.randomUUID();

        TransferResponse cachedResponse = new TransferResponse(
                txId, sourceId, targetId, 5000L, "SUCCESS", Instant.now()
        );
        String cachedJson = objectMapper.writeValueAsString(cachedResponse);

        IdempotencyRecord record = new IdempotencyRecord(key, "hash", IdempotencyStatus.COMPLETED);
        record.setResponseBody(cachedJson);
        record.setStatusCode(200);

        when(idempotencyRepository.findById(key)).thenReturn(Optional.of(record));

        TransferRequest request = new TransferRequest(sourceId, targetId, 5000L);
        TransferResponse response = transferService.transfer(key, request);

        assertThat(response.transactionId()).isEqualTo(txId);
        assertThat(response.amount()).isEqualTo(5000L);
        assertThat(response.status()).isEqualTo("SUCCESS");

        verifyNoInteractions(walletRepository, transactionRepository, ledgerEntryRepository);
    }

    @Test
    @DisplayName("Deve lançar IdempotencyConflictException quando a chave de idempotência estiver em processamento concorrente")
    void shouldFailWithConflictWhenIdempotencyKeyIsCurrentlyProcessing() {
        String key = "processing-key-456";
        UUID sourceId = UUID.randomUUID();
        UUID targetId = UUID.randomUUID();

        IdempotencyRecord record = new IdempotencyRecord(key, "hash", IdempotencyStatus.PROCESSING);
        when(idempotencyRepository.findById(key)).thenReturn(Optional.of(record));

        TransferRequest request = new TransferRequest(sourceId, targetId, 5000L);

        assertThatThrownBy(() -> transferService.transfer(key, request))
                .isInstanceOf(IdempotencyConflictException.class)
                .hasMessageContaining(key);

        verifyNoInteractions(walletRepository, transactionRepository, ledgerEntryRepository);
    }
}

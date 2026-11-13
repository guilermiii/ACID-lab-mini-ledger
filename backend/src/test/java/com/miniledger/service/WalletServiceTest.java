package com.miniledger.service;

import com.miniledger.dto.CreateWalletRequest;
import com.miniledger.dto.WalletResponse;
import com.miniledger.entity.Wallet;
import com.miniledger.entity.WalletStatus;
import com.miniledger.exception.WalletAlreadyExistsException;
import com.miniledger.exception.WalletNotFoundException;
import com.miniledger.repository.WalletRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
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
class WalletServiceTest {

    @Mock
    private WalletRepository walletRepository;

    @InjectMocks
    private WalletService walletService;

    @Test
    @DisplayName("Deve criar uma nova carteira com sucesso quando o usuário ainda não possui carteira para o ativo")
    void shouldCreateWalletSuccessfully() {
        CreateWalletRequest request = new CreateWalletRequest("user_123", "BRL");
        UUID generatedId = UUID.randomUUID();

        when(walletRepository.existsByUserIdAndAssetType("user_123", "BRL")).thenReturn(false);
        when(walletRepository.save(any(Wallet.class))).thenAnswer(invocation -> {
            Wallet wallet = invocation.getArgument(0);
            wallet.setId(generatedId);
            wallet.setCreatedAt(Instant.now());
            wallet.setUpdatedAt(Instant.now());
            return wallet;
        });

        WalletResponse response = walletService.createWallet(request);

        assertThat(response).isNotNull();
        assertThat(response.walletId()).isEqualTo(generatedId);
        assertThat(response.userId()).isEqualTo("user_123");
        assertThat(response.assetType()).isEqualTo("BRL");
        assertThat(response.status()).isEqualTo(WalletStatus.ACTIVE);
        assertThat(response.balance()).isEqualTo(0L);

        verify(walletRepository, times(1)).existsByUserIdAndAssetType("user_123", "BRL");
        verify(walletRepository, times(1)).save(any(Wallet.class));
    }

    @Test
    @DisplayName("Deve lançar WalletAlreadyExistsException ao tentar criar carteira para usuário e ativo já existentes")
    void shouldFailWhenWalletAlreadyExistsForUserAndAsset() {
        CreateWalletRequest request = new CreateWalletRequest("user_123", "BRL");

        when(walletRepository.existsByUserIdAndAssetType("user_123", "BRL")).thenReturn(true);

        assertThatThrownBy(() -> walletService.createWallet(request))
                .isInstanceOf(WalletAlreadyExistsException.class)
                .hasMessageContaining("user_123")
                .hasMessageContaining("BRL");

        verify(walletRepository, times(1)).existsByUserIdAndAssetType("user_123", "BRL");
        verify(walletRepository, never()).save(any(Wallet.class));
    }

    @Test
    @DisplayName("Deve consultar carteira por ID com sucesso")
    void shouldGetWalletByIdSuccessfully() {
        UUID walletId = UUID.randomUUID();
        Wallet wallet = new Wallet(walletId, "user_123", "BRL", WalletStatus.ACTIVE, 1500L);
        wallet.setCreatedAt(Instant.now());

        when(walletRepository.findById(walletId)).thenReturn(Optional.of(wallet));

        WalletResponse response = walletService.getWalletById(walletId);

        assertThat(response).isNotNull();
        assertThat(response.walletId()).isEqualTo(walletId);
        assertThat(response.userId()).isEqualTo("user_123");
        assertThat(response.balance()).isEqualTo(1500L);
        assertThat(response.status()).isEqualTo(WalletStatus.ACTIVE);

        verify(walletRepository, times(1)).findById(walletId);
    }

    @Test
    @DisplayName("Deve lançar WalletNotFoundException ao consultar carteira inexistente")
    void shouldFailWhenGettingNonExistentWallet() {
        UUID walletId = UUID.randomUUID();

        when(walletRepository.findById(walletId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> walletService.getWalletById(walletId))
                .isInstanceOf(WalletNotFoundException.class)
                .hasMessageContaining(walletId.toString());

        verify(walletRepository, times(1)).findById(walletId);
    }

    @Test
    @DisplayName("Deve listar todas as carteiras cadastradas com sucesso")
    void shouldGetAllWalletsSuccessfully() {
        UUID walletId1 = UUID.randomUUID();
        UUID walletId2 = UUID.randomUUID();
        Wallet wallet1 = new Wallet(walletId1, "user_1", "BRL", WalletStatus.ACTIVE, 1000L);
        Wallet wallet2 = new Wallet(walletId2, "user_2", "BRL", WalletStatus.ACTIVE, 2000L);

        when(walletRepository.findAll()).thenReturn(List.of(wallet1, wallet2));

        List<WalletResponse> result = walletService.getAllWallets();

        assertThat(result).hasSize(2);
        assertThat(result.get(0).walletId()).isEqualTo(walletId1);
        assertThat(result.get(1).walletId()).isEqualTo(walletId2);

        verify(walletRepository, times(1)).findAll();
    }
}

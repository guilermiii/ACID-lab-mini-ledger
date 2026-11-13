package com.miniledger.service;

import com.miniledger.dto.CreateWalletRequest;
import com.miniledger.dto.WalletResponse;
import com.miniledger.entity.Wallet;
import com.miniledger.entity.WalletStatus;
import com.miniledger.exception.WalletAlreadyExistsException;
import com.miniledger.exception.WalletNotFoundException;
import com.miniledger.repository.WalletRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class WalletService {

    private final WalletRepository walletRepository;

    public WalletService(WalletRepository walletRepository) {
        this.walletRepository = walletRepository;
    }

    @Transactional
    public WalletResponse createWallet(CreateWalletRequest request) {
        String assetType = (request.assetType() == null || request.assetType().isBlank()) ? "BRL" : request.assetType().toUpperCase();

        if (walletRepository.existsByUserIdAndAssetType(request.userId(), assetType)) {
            throw new WalletAlreadyExistsException(request.userId(), assetType);
        }

        Wallet wallet = new Wallet(null, request.userId(), assetType, WalletStatus.ACTIVE, 0L);
        Wallet saved = walletRepository.save(wallet);

        return WalletResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public WalletResponse getWalletById(UUID id) {
        Wallet wallet = walletRepository.findById(id)
                .orElseThrow(() -> new WalletNotFoundException(id));
        return WalletResponse.from(wallet);
    }

    @Transactional(readOnly = true)
    public List<WalletResponse> getAllWallets() {
        return walletRepository.findAll().stream()
                .map(WalletResponse::from)
                .toList();
    }
}

package com.miniledger.entity;

import com.miniledger.exception.InsufficientFundsException;
import jakarta.persistence.*;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "wallets")
public class Wallet {

    public static final UUID SYSTEM_RESERVE_ID = UUID.fromString("00000000-0000-0000-0000-000000000000");

    @Id
    private UUID id;

    @Column(name = "user_id", nullable = false, length = 64)
    private String userId;

    @Column(name = "asset_type", nullable = false, length = 16)
    private String assetType;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    private WalletStatus status;

    @Column(name = "balance", nullable = false)
    private Long balance = 0L;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public Wallet() {
    }

    public Wallet(UUID id, String userId, String assetType, WalletStatus status, Long balance) {
        this.id = id;
        this.userId = userId;
        this.assetType = assetType;
        this.status = status;
        this.balance = balance != null ? balance : 0L;
    }

    @PrePersist
    public void prePersist() {
        Instant now = Instant.now();
        if (this.id == null) {
            this.id = UUID.randomUUID();
        }
        if (this.status == null) {
            this.status = WalletStatus.ACTIVE;
        }
        if (this.balance == null) {
            this.balance = 0L;
        }
        if (this.createdAt == null) {
            this.createdAt = now;
        }
        if (this.updatedAt == null) {
            this.updatedAt = now;
        }
    }

    @PreUpdate
    public void preUpdate() {
        this.updatedAt = Instant.now();
    }

    public boolean isSystemReserve() {
        return SYSTEM_RESERVE_ID.equals(this.id);
    }

    public void credit(long amount) {
        if (amount <= 0) {
            throw new IllegalArgumentException("Valor para crédito deve ser estritamente maior que zero");
        }
        this.balance += amount;
    }

    public void debit(long amount) {
        if (amount <= 0) {
            throw new IllegalArgumentException("Valor para débito deve ser estritamente maior que zero");
        }
        if (!isSystemReserve() && this.balance < amount) {
            throw new InsufficientFundsException(this.id, amount, this.balance);
        }
        this.balance -= amount;
    }

    public UUID getId() {
        return id;
    }

    public void setId(UUID id) {
        this.id = id;
    }

    public String getUserId() {
        return userId;
    }

    public void setUserId(String userId) {
        this.userId = userId;
    }

    public String getAssetType() {
        return assetType;
    }

    public void setAssetType(String assetType) {
        this.assetType = assetType;
    }

    public WalletStatus getStatus() {
        return status;
    }

    public void setStatus(WalletStatus status) {
        this.status = status;
    }

    public Long getBalance() {
        return balance;
    }

    public void setBalance(Long balance) {
        this.balance = balance;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Wallet wallet = (Wallet) o;
        return Objects.equals(id, wallet.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }
}

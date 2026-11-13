package com.miniledger.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.miniledger.dto.CreateWalletRequest;
import com.miniledger.dto.DepositRequest;
import com.miniledger.dto.StatementResponse;
import com.miniledger.dto.WalletResponse;
import com.miniledger.entity.WalletStatus;
import com.miniledger.exception.WalletNotFoundException;
import com.miniledger.service.DepositService;
import com.miniledger.service.StatementService;
import com.miniledger.service.WalletService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(WalletController.class)
class WalletControllerTest {

    @Autowired
    private MockMvc mockMvc;

    private final ObjectMapper objectMapper = new ObjectMapper().findAndRegisterModules();

    @MockitoBean
    private WalletService walletService;

    @MockitoBean
    private DepositService depositService;

    @MockitoBean
    private StatementService statementService;

    @Test
    @DisplayName("POST /api/v1/wallets - Deve retornar 201 Created ao criar carteira")
    void shouldReturn201WhenCreatingWallet() throws Exception {
        UUID walletId = UUID.randomUUID();
        CreateWalletRequest request = new CreateWalletRequest("user_123", "BRL");
        WalletResponse response = new WalletResponse(walletId, "user_123", "BRL", WalletStatus.ACTIVE, 0L, Instant.now());

        when(walletService.createWallet(any(CreateWalletRequest.class))).thenReturn(response);

        mockMvc.perform(post("/api/v1/wallets")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.wallet_id").value(walletId.toString()))
                .andExpect(jsonPath("$.user_id").value("user_123"))
                .andExpect(jsonPath("$.balance").value(0));
    }

    @Test
    @DisplayName("GET /api/v1/wallets/{id} - Deve retornar 200 OK com dados da carteira")
    void shouldReturn200WhenGettingWallet() throws Exception {
        UUID walletId = UUID.randomUUID();
        WalletResponse response = new WalletResponse(walletId, "user_123", "BRL", WalletStatus.ACTIVE, 5000L, Instant.now());

        when(walletService.getWalletById(walletId)).thenReturn(response);

        mockMvc.perform(get("/api/v1/wallets/{id}", walletId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.wallet_id").value(walletId.toString()))
                .andExpect(jsonPath("$.balance").value(5000));
    }

    @Test
    @DisplayName("GET /api/v1/wallets/{id} - Deve retornar 404 Not Found quando carteira não existir")
    void shouldReturn404WhenWalletNotFound() throws Exception {
        UUID walletId = UUID.randomUUID();
        when(walletService.getWalletById(walletId)).thenThrow(new WalletNotFoundException(walletId));

        mockMvc.perform(get("/api/v1/wallets/{id}", walletId))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.title").value("Carteira Não Encontrada"))
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    @DisplayName("POST /api/v1/wallets/{id}/deposits - Deve retornar 200 OK ao efetuar depósito")
    void shouldReturn200WhenDepositing() throws Exception {
        UUID walletId = UUID.randomUUID();
        DepositRequest request = new DepositRequest(10000L);
        WalletResponse response = new WalletResponse(walletId, "user_123", "BRL", WalletStatus.ACTIVE, 10000L, Instant.now());

        when(depositService.deposit(eq(walletId), eq(10000L))).thenReturn(response);

        mockMvc.perform(post("/api/v1/wallets/{id}/deposits", walletId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.balance").value(10000));
    }

    @Test
    @DisplayName("GET /api/v1/wallets/{id}/statement - Deve retornar 200 OK com extrato paginado")
    void shouldReturn200WhenGettingStatement() throws Exception {
        UUID walletId = UUID.randomUUID();
        StatementResponse response = new StatementResponse(walletId, 10000L, 0, 20, 0, 0, Collections.emptyList());

        when(statementService.getStatement(walletId, 0, 20)).thenReturn(response);

        mockMvc.perform(get("/api/v1/wallets/{id}/statement?page=0&limit=20", walletId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.wallet_id").value(walletId.toString()))
                .andExpect(jsonPath("$.consolidated_balance").value(10000));
    }

    @Test
    @DisplayName("GET /api/v1/wallets - Deve retornar 200 OK com lista de carteiras")
    void shouldReturn200WhenListingWallets() throws Exception {
        UUID walletId1 = UUID.randomUUID();
        WalletResponse response1 = new WalletResponse(walletId1, "user_1", "BRL", WalletStatus.ACTIVE, 1000L, Instant.now());

        when(walletService.getAllWallets()).thenReturn(List.of(response1));

        mockMvc.perform(get("/api/v1/wallets"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].wallet_id").value(walletId1.toString()))
                .andExpect(jsonPath("$[0].user_id").value("user_1"))
                .andExpect(jsonPath("$[0].balance").value(1000));
    }
}

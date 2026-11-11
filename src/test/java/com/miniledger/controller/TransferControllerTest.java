package com.miniledger.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.miniledger.dto.TransferRequest;
import com.miniledger.dto.TransferResponse;
import com.miniledger.exception.IdempotencyConflictException;
import com.miniledger.exception.InsufficientFundsException;
import com.miniledger.service.TransferService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(TransferController.class)
class TransferControllerTest {

    @Autowired
    private MockMvc mockMvc;

    private final ObjectMapper objectMapper = new ObjectMapper().findAndRegisterModules();

    @MockitoBean
    private TransferService transferService;

    @Test
    @DisplayName("POST /api/v1/transfers - Deve retornar 200 OK ao efetuar transferência com header Idempotency-Key")
    void shouldReturn200WhenTransferringSuccessfully() throws Exception {
        UUID sourceId = UUID.randomUUID();
        UUID targetId = UUID.randomUUID();
        UUID txId = UUID.randomUUID();
        String idempotencyKey = UUID.randomUUID().toString();

        TransferRequest request = new TransferRequest(sourceId, targetId, 5000L);
        TransferResponse response = new TransferResponse(txId, sourceId, targetId, 5000L, "SUCCESS", Instant.now());

        when(transferService.transfer(eq(idempotencyKey), any(TransferRequest.class))).thenReturn(response);

        mockMvc.perform(post("/api/v1/transfers")
                        .header("Idempotency-Key", idempotencyKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.transaction_id").value(txId.toString()))
                .andExpect(jsonPath("$.source_wallet_id").value(sourceId.toString()))
                .andExpect(jsonPath("$.target_wallet_id").value(targetId.toString()))
                .andExpect(jsonPath("$.amount").value(5000))
                .andExpect(jsonPath("$.status").value("SUCCESS"));
    }

    @Test
    @DisplayName("POST /api/v1/transfers - Deve retornar 400 Bad Request quando header Idempotency-Key estiver ausente")
    void shouldReturn400WhenIdempotencyKeyHeaderIsMissing() throws Exception {
        UUID sourceId = UUID.randomUUID();
        UUID targetId = UUID.randomUUID();
        TransferRequest request = new TransferRequest(sourceId, targetId, 5000L);

        mockMvc.perform(post("/api/v1/transfers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Cabeçalho Obrigatório Ausente"));
    }

    @Test
    @DisplayName("POST /api/v1/transfers - Deve retornar 422 Unprocessable Entity quando saldo for insuficiente")
    void shouldReturn422WhenInsufficientFunds() throws Exception {
        UUID sourceId = UUID.randomUUID();
        UUID targetId = UUID.randomUUID();
        String idempotencyKey = UUID.randomUUID().toString();
        TransferRequest request = new TransferRequest(sourceId, targetId, 5000L);

        when(transferService.transfer(eq(idempotencyKey), any(TransferRequest.class)))
                .thenThrow(new InsufficientFundsException(sourceId, 5000L, 1000L));

        mockMvc.perform(post("/api/v1/transfers")
                        .header("Idempotency-Key", idempotencyKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.title").value("Saldo Insuficiente"))
                .andExpect(jsonPath("$.status").value(422));
    }

    @Test
    @DisplayName("POST /api/v1/transfers - Deve retornar 409 Conflict quando idempotency key estiver em processamento concorrente")
    void shouldReturn409WhenIdempotencyKeyConflict() throws Exception {
        UUID sourceId = UUID.randomUUID();
        UUID targetId = UUID.randomUUID();
        String idempotencyKey = "concurrent-key";
        TransferRequest request = new TransferRequest(sourceId, targetId, 5000L);

        when(transferService.transfer(eq(idempotencyKey), any(TransferRequest.class)))
                .thenThrow(new IdempotencyConflictException(idempotencyKey));

        mockMvc.perform(post("/api/v1/transfers")
                        .header("Idempotency-Key", idempotencyKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.title").value("Conflito de Idempotência"))
                .andExpect(jsonPath("$.status").value(409));
    }

    @Test
    @DisplayName("POST /api/v1/transfers - Deve retornar 400 Bad Request quando payload for inválido (amount negativo)")
    void shouldReturn400WhenPayloadIsInvalid() throws Exception {
        UUID sourceId = UUID.randomUUID();
        UUID targetId = UUID.randomUUID();
        TransferRequest request = new TransferRequest(sourceId, targetId, -100L);

        mockMvc.perform(post("/api/v1/transfers")
                        .header("Idempotency-Key", "key-123")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Requisição Inválida"));
    }
}

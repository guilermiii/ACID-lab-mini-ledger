package com.miniledger.controller;

import com.miniledger.dto.TransferRequest;
import com.miniledger.dto.TransferResponse;
import com.miniledger.service.TransferService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/transfers")
@Tag(name = "Transferências P2P", description = "Transferências financeiras atômicas entre carteiras com idempotência e partidas dobradas")
public class TransferController {

    private final TransferService transferService;

    public TransferController(TransferService transferService) {
        this.transferService = transferService;
    }

    @PostMapping
    @Operation(
            summary = "Executar transferência P2P",
            description = "Transfere fundos entre duas carteiras distintas com bloqueio pessimista ordenado (ORDER BY wallet_id ASC) " +
                    "para prevenção de deadlocks, verificação atômica de saldo e cache de idempotência."
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Transferência concluída com sucesso ou retornada do cache de idempotência",
                    content = @Content(schema = @Schema(implementation = TransferResponse.class))),
            @ApiResponse(responseCode = "400", description = "Cabeçalho Idempotency-Key ausente ou payload inválido (mesma carteira, valor <= 0)",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "404", description = "Carteira de origem ou destino não encontrada",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "409", description = "Conflito: A mesma Idempotency-Key está sendo processada concorrentemente",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "422", description = "Saldo insuficiente na carteira de origem",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    })
    public ResponseEntity<TransferResponse> transfer(
            @Parameter(name = "Idempotency-Key", in = ParameterIn.HEADER, required = true,
                    description = "UUID único identificando a requisição para garantia de idempotência",
                    example = "9b1deb4d-3b7d-4bad-9bdd-2b0d7b3dcb6d")
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            @Valid @RequestBody TransferRequest request) {
        TransferResponse response = transferService.transfer(idempotencyKey, request);
        return ResponseEntity.ok(response);
    }
}

package com.miniledger.controller;

import com.miniledger.dto.CreateWalletRequest;
import com.miniledger.dto.DepositRequest;
import com.miniledger.dto.StatementResponse;
import com.miniledger.dto.WalletResponse;
import com.miniledger.service.DepositService;
import com.miniledger.service.StatementService;
import com.miniledger.service.WalletService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/wallets")
@Tag(name = "Carteiras & Depósitos", description = "Gerenciamento de contas digitais, consultas de saldo, depósitos primários e extratos")
public class WalletController {

    private final WalletService walletService;
    private final DepositService depositService;
    private final StatementService statementService;

    public WalletController(WalletService walletService,
                            DepositService depositService,
                            StatementService statementService) {
        this.walletService = walletService;
        this.depositService = depositService;
        this.statementService = statementService;
    }

    @GetMapping
    @Operation(summary = "Listar todas as carteiras", description = "Retorna a listagem de todas as carteiras digitais cadastradas no sistema.")
    @ApiResponse(responseCode = "200", description = "Lista de carteiras retornada com sucesso")
    public ResponseEntity<List<WalletResponse>> getAllWallets() {
        List<WalletResponse> response = walletService.getAllWallets();
        return ResponseEntity.ok(response);
    }

    @PostMapping
    @Operation(summary = "Criar nova carteira", description = "Cria uma carteira digital vinculada a um usuário e tipo de ativo (ex: BRL). Cada usuário pode ter apenas uma carteira ativa por ativo.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "201", description = "Carteira criada com sucesso",
                    content = @Content(schema = @Schema(implementation = WalletResponse.class))),
            @ApiResponse(responseCode = "400", description = "Payload inválido ou campos obrigatórios ausentes",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "409", description = "Usuário já possui carteira para o ativo informado",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    })
    public ResponseEntity<WalletResponse> createWallet(@Valid @RequestBody CreateWalletRequest request) {
        WalletResponse response = walletService.createWallet(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Consultar saldo e dados da carteira", description = "Retorna os detalhes de uma carteira específica pelo seu UUID.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Carteira encontrada com sucesso",
                    content = @Content(schema = @Schema(implementation = WalletResponse.class))),
            @ApiResponse(responseCode = "404", description = "Carteira não encontrada",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    })
    public ResponseEntity<WalletResponse> getWallet(
            @Parameter(description = "UUID da carteira", example = "3fa85f64-5717-4562-b3fc-2c963f66afa6")
            @PathVariable UUID id) {
        WalletResponse response = walletService.getWalletById(id);
        return ResponseEntity.ok(response);
    }

    @PostMapping("/{id}/deposits")
    @Operation(summary = "Aporte primário de saldo (Cash-in)", description = "Injeta liquidez na carteira debitando da conta técnica do sistema (SYSTEM_RESERVE) e creditando na carteira do usuário com partidas dobradas rigorosamente zero.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Depósito realizado com sucesso",
                    content = @Content(schema = @Schema(implementation = WalletResponse.class))),
            @ApiResponse(responseCode = "400", description = "Valor do depósito inválido ou negativo",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "404", description = "Carteira de destino não encontrada",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    })
    public ResponseEntity<WalletResponse> deposit(
            @Parameter(description = "UUID da carteira de destino", example = "3fa85f64-5717-4562-b3fc-2c963f66afa6")
            @PathVariable UUID id,
            @Valid @RequestBody DepositRequest request) {
        WalletResponse response = depositService.deposit(id, request.amount());
        return ResponseEntity.ok(response);
    }

    @GetMapping("/{id}/statement")
    @Operation(summary = "Consultar extrato paginado", description = "Retorna os lançamentos contábeis cronológicos (append-only) e o saldo consolidado conciliado.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Extrato consultado com sucesso",
                    content = @Content(schema = @Schema(implementation = StatementResponse.class))),
            @ApiResponse(responseCode = "404", description = "Carteira não encontrada",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    })
    public ResponseEntity<StatementResponse> getStatement(
            @Parameter(description = "UUID da carteira", example = "3fa85f64-5717-4562-b3fc-2c963f66afa6")
            @PathVariable UUID id,
            @Parameter(description = "Número da página (iniciando em 0)", example = "0")
            @RequestParam(defaultValue = "0") int page,
            @Parameter(description = "Quantidade de registros por página", example = "20")
            @RequestParam(defaultValue = "20") int limit) {
        StatementResponse response = statementService.getStatement(id, page, limit);
        return ResponseEntity.ok(response);
    }
}

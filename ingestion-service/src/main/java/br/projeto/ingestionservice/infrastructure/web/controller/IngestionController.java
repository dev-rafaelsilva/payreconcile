package br.projeto.ingestionservice.infrastructure.web.controller;

import br.projeto.ingestionservice.application.service.TransactionIngestionService;
import br.projeto.ingestionservice.domain.model.GatewayType;
import br.projeto.ingestionservice.infrastructure.web.dto.IncomingTransactionWebhookRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/webhooks")
@RequiredArgsConstructor
public class IngestionController {

    private final TransactionIngestionService ingestionService;

    @PostMapping("/{gateway}")
    public ResponseEntity<Void> receiveWebhook(
            @PathVariable String gateway,
            @Valid @RequestBody IncomingTransactionWebhookRequest request
    ) {
        GatewayType gatewayType = GatewayType.valueOf(gateway.toUpperCase());
        ingestionService.ingest(gatewayType, request);
        return ResponseEntity.accepted().build();
    }
}

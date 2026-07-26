package br.projeto.ingestionservice.infrastructure.messaging;

import br.projeto.ingestionservice.domain.model.GatewayType;
import br.projeto.ingestionservice.domain.model.TransactionStatus;

import java.math.BigDecimal;
import java.time.Instant;

public record TransactionReceivedEvent(
        Long transactionId,
        GatewayType gatewayName,
        String externalTransactionId,
        String orderReference,
        BigDecimal amount,
        String currency,
        TransactionStatus status,
        Instant receivedAt
) {}

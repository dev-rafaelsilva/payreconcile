package br.projeto.ingestionservice.infrastructure.web.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;

public record IncomingTransactionWebhookRequest (
        @NotBlank String externalTransactionId,
        String orderReference,
        @NotNull @Positive BigDecimal amount,
        @NotBlank String currency,
        @NotBlank String status
){}

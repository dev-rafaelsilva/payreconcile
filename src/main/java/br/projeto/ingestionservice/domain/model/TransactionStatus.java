package br.projeto.ingestionservice.domain.model;

public enum TransactionStatus {
    PAID,
    PENDING,
    FAILED,
    REFUNDED,
    CHARGEBACK
}

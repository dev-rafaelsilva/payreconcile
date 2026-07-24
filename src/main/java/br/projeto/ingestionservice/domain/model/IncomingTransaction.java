package br.projeto.ingestionservice.domain.model;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(
        name="incoming_transaction",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_gateway_external_id",
                columnNames = {"gateway_name", "external_transaction_id"}
        )
)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class IncomingTransaction {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(name = "gateway_name", nullable = false, length = 30)
    private GatewayType gatewayName;

    // ID da transação no sistema do gateway — chave de idempotência junto com gatewayName
    @Column(name = "external_transaction_id", nullable = false, length = 100)
    private String externalTransactionId;

    // Referência ao pedido interno, informada pelo gateway (ex: metadata do checkout)
    @Column(name = "order_reference", length = 100)
    private String orderReference;

    @Column(name = "amount", nullable = false, precision = 12, scale = 2)
    private BigDecimal amount;

    @Column(name = "currency", nullable = false, length = 3)
    private String currency;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private TransactionStatus status;

    @Lob
    @Column(name = "raw_payload")
    private String rawPayload;

    @Column(name = "received_at", nullable = false)
    private Instant receivedAt;

    public IncomingTransaction(
            GatewayType gatewayName,
            String externalTransactionId,
            String orderReference,
            BigDecimal amount,
            String currency,
            TransactionStatus status,
            String rawPayload
    ) {
        this.gatewayName = gatewayName;
        this.externalTransactionId = externalTransactionId;
        this.orderReference = orderReference;
        this.amount = amount;
        this.currency = currency;
        this.status = status;
        this.rawPayload = rawPayload;
        this.receivedAt = Instant.now();
    }
}

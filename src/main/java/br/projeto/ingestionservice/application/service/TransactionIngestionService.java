package br.projeto.ingestionservice.application.service;

import br.projeto.ingestionservice.domain.model.GatewayType;
import br.projeto.ingestionservice.domain.model.IncomingTransaction;
import br.projeto.ingestionservice.domain.model.TransactionStatus;
import br.projeto.ingestionservice.domain.repository.IncomingTransactionRepository;
import br.projeto.ingestionservice.infrastructure.messaging.TransactionEventPublisher;
import br.projeto.ingestionservice.infrastructure.messaging.TransactionReceivedEvent;
import br.projeto.ingestionservice.infrastructure.web.dto.IncomingTransactionWebhookRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

@Service
@RequiredArgsConstructor
@Slf4j
public class TransactionIngestionService {

    private final IncomingTransactionRepository repository;
    private final TransactionEventPublisher eventPublisher;
    private final ObjectMapper objectMapper;

    @Transactional
    public void ingest(GatewayType gateway, IncomingTransactionWebhookRequest request) {

        // Guarda de idempotência a nível de aplicação — evita trabalho desnecessário
        // na maioria dos casos. A constraint única no banco é a garantia final,
        // pra cobrir race condition de dois webhooks chegando ao mesmo tempo.
        if (repository.existsByGatewayNameAndExternalTransactionId(gateway, request.externalTransactionId())) {
            log.info("Transação duplicada ignorada: gateway={}, externalTransactionId={}",
                    gateway, request.externalTransactionId());
            return;
        }

        IncomingTransaction transaction = new IncomingTransaction(
                gateway,
                request.externalTransactionId(),
                request.orderReference(),
                request.amount(),
                request.currency(),
                TransactionStatus.valueOf(request.status().toUpperCase()),
                toRawPayload(request)
        );

        try {
            transaction = repository.save(transaction);
        } catch (DataIntegrityViolationException e) {
            // Segunda camada de proteção: a constraint única do banco pegou uma
            // corrida entre duas requisições simultâneas com o mesmo ID externo.
            log.warn("Race condition de idempotência detectada pela constraint do banco: gateway={}, externalTransactionId={}",
                    gateway, request.externalTransactionId());
            return;
        }

        eventPublisher.publish(new TransactionReceivedEvent(
                transaction.getId(),
                transaction.getGatewayName(),
                transaction.getExternalTransactionId(),
                transaction.getOrderReference(),
                transaction.getAmount(),
                transaction.getCurrency(),
                transaction.getStatus(),
                transaction.getReceivedAt()
        ));
    }

    private String toRawPayload(IncomingTransactionWebhookRequest request) {
        try {
            return objectMapper.writeValueAsString(request);
        } catch (Exception e) {
            log.warn("Falha ao serializar payload bruto", e);
            return null;
        }
    }
}

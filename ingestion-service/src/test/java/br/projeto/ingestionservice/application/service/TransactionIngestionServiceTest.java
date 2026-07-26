package br.projeto.ingestionservice.application.service;

import br.projeto.ingestionservice.domain.model.GatewayType;
import br.projeto.ingestionservice.domain.model.IncomingTransaction;
import br.projeto.ingestionservice.domain.model.TransactionStatus;
import br.projeto.ingestionservice.domain.repository.IncomingTransactionRepository;
import br.projeto.ingestionservice.infrastructure.messaging.TransactionEventPublisher;
import br.projeto.ingestionservice.infrastructure.messaging.TransactionReceivedEvent;
import br.projeto.ingestionservice.infrastructure.web.dto.IncomingTransactionWebhookRequest;
import tools.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

import java.math.BigDecimal;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TransactionIngestionServiceTest {

    @Mock
    private IncomingTransactionRepository repository;

    @Mock
    private TransactionEventPublisher eventPublisher;

    @InjectMocks
    private TransactionIngestionService service;

    private final tools.jackson.databind.ObjectMapper objectMapper = new ObjectMapper();

    private IncomingTransactionWebhookRequest validRequest;

    @BeforeEach
    void setUp() {
        service = new TransactionIngestionService(repository, eventPublisher, objectMapper);

        validRequest = new IncomingTransactionWebhookRequest(
                "MP-12345",
                "ORDER-001",
                new BigDecimal("150.00"),
                "BRL",
                "paid"
        );
    }

    @Test
    void deveSalvarEPublicarEventoQuandoTransacaoNaoExiste() {
        when(repository.existsByGatewayNameAndExternalTransactionId(GatewayType.MERCADO_PAGO, "MP-12345"))
                .thenReturn(false);

        when(repository.save(any(IncomingTransaction.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        service.ingest(GatewayType.MERCADO_PAGO, validRequest);

        verify(repository, times(1)).save(any(IncomingTransaction.class));
        verify(eventPublisher, times(1)).publish(any(TransactionReceivedEvent.class));
    }

    @Test
    void naoDeveSalvarNemPublicarQuandoTransacaoJaExiste() {
        when(repository.existsByGatewayNameAndExternalTransactionId(GatewayType.MERCADO_PAGO, "MP-12345"))
                .thenReturn(true);

        service.ingest(GatewayType.MERCADO_PAGO, validRequest);

        verify(repository, never()).save(any());
        verify(eventPublisher, never()).publish(any());
    }

    @Test
    void naoDevePublicarEventoQuandoConstraintDeBancoDetectaRaceCondition() {
        when(repository.existsByGatewayNameAndExternalTransactionId(GatewayType.MERCADO_PAGO, "MP-12345"))
                .thenReturn(false);

        when(repository.save(any(IncomingTransaction.class)))
                .thenThrow(new DataIntegrityViolationException("constraint violation simulada"));

        service.ingest(GatewayType.MERCADO_PAGO, validRequest);

        verify(eventPublisher, never()).publish(any());
    }

    @Test
    void deveMapearCorretamenteOsCamposDaTransacaoSalva() {
        when(repository.existsByGatewayNameAndExternalTransactionId(any(), any()))
                .thenReturn(false);
        when(repository.save(any(IncomingTransaction.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        service.ingest(GatewayType.MERCADO_PAGO, validRequest);

        verify(repository).save(argThat(transaction ->
                transaction.getGatewayName() == GatewayType.MERCADO_PAGO
                        && transaction.getExternalTransactionId().equals("MP-12345")
                        && transaction.getAmount().compareTo(new BigDecimal("150.00")) == 0
                        && transaction.getStatus() == TransactionStatus.PAID
        ));
    }
}
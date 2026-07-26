package br.projeto.ingestionservice.infrastructure.web;

import br.projeto.ingestionservice.application.service.TransactionIngestionService;
import br.projeto.ingestionservice.domain.model.GatewayType;
import br.projeto.ingestionservice.infrastructure.web.controller.IngestionController;
import br.projeto.ingestionservice.infrastructure.web.dto.IncomingTransactionWebhookRequest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.ResponseEntity;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class IngestionControllerTest {

    @Mock
    private TransactionIngestionService ingestionService;

    @InjectMocks
    private IngestionController controller;

    @Test
    void deveRetornar202ERepassarGatewayCorretoParaOService() {
        IncomingTransactionWebhookRequest request = new IncomingTransactionWebhookRequest(
                "MP-12345", "ORDER-001", new BigDecimal("150.00"), "BRL", "paid");

        ResponseEntity<Void> response = controller.receiveWebhook("mercado_pago", request);

        assertThat(response.getStatusCode().value()).isEqualTo(202);
        verify(ingestionService).ingest(eq(GatewayType.MERCADO_PAGO), eq(request));
    }

    @Test
    void deveConverterNomeDoGatewayCorretamenteParaOEnum() {
        IncomingTransactionWebhookRequest request = new IncomingTransactionWebhookRequest(
                "STRIPE-999", "ORDER-002", new BigDecimal("50.00"), "USD", "paid");

        controller.receiveWebhook("stripe", request);

        verify(ingestionService).ingest(eq(GatewayType.STRIPE), eq(request));
    }
}
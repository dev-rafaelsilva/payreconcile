package br.projeto.ingestionservice.domain.repository;

import br.projeto.ingestionservice.domain.model.GatewayType;
import br.projeto.ingestionservice.domain.model.IncomingTransaction;
import br.projeto.ingestionservice.domain.model.TransactionStatus;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Transactional
class IncomingTransactionRepositoryTest {

    @Autowired
    private IncomingTransactionRepository repository;

    @Test
    void deveRetornarTrueQuandoTransacaoJaExisteParaGatewayEIdExterno() {
        repository.saveAndFlush(new IncomingTransaction(
                GatewayType.MERCADO_PAGO,
                "MP-TEST-001",
                "ORDER-001",
                new BigDecimal("150.00"),
                "BRL",
                TransactionStatus.PAID,
                null
        ));

        boolean existe = repository.existsByGatewayNameAndExternalTransactionId(
                GatewayType.MERCADO_PAGO, "MP-TEST-001");

        assertThat(existe).isTrue();
    }

    @Test
    void deveRetornarFalseQuandoTransacaoNaoExiste() {
        boolean existe = repository.existsByGatewayNameAndExternalTransactionId(
                GatewayType.STRIPE, "NAO-EXISTE-TEST");

        assertThat(existe).isFalse();
    }

    @Test
    void deveImpedirDuplicataDoMesmoGatewayEIdExternoViaConstraint() {
        repository.saveAndFlush(new IncomingTransaction(
                GatewayType.MERCADO_PAGO,
                "MP-TEST-002",
                "ORDER-002",
                new BigDecimal("50.00"),
                "BRL",
                TransactionStatus.PAID,
                null
        ));

        IncomingTransaction duplicata = new IncomingTransaction(
                GatewayType.MERCADO_PAGO,
                "MP-TEST-002",
                "ORDER-003",
                new BigDecimal("75.00"),
                "BRL",
                TransactionStatus.PAID,
                null
        );

        assertThatThrownBy(() -> repository.saveAndFlush(duplicata))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void devePermitirMesmoIdExternoEmGatewaysDiferentes() {
        repository.saveAndFlush(new IncomingTransaction(
                GatewayType.MERCADO_PAGO,
                "TXN-TEST-SAME-ID",
                "ORDER-004",
                new BigDecimal("100.00"),
                "BRL",
                TransactionStatus.PAID,
                null
        ));

        IncomingTransaction outroGateway = new IncomingTransaction(
                GatewayType.STRIPE,
                "TXN-TEST-SAME-ID",
                "ORDER-005",
                new BigDecimal("200.00"),
                "USD",
                TransactionStatus.PAID,
                null
        );

        repository.saveAndFlush(outroGateway);

        assertThat(repository.existsByGatewayNameAndExternalTransactionId(GatewayType.MERCADO_PAGO, "TXN-TEST-SAME-ID")).isTrue();
        assertThat(repository.existsByGatewayNameAndExternalTransactionId(GatewayType.STRIPE, "TXN-TEST-SAME-ID")).isTrue();
    }
}
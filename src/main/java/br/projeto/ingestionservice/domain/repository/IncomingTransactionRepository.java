package br.projeto.ingestionservice.domain.repository;

import br.projeto.ingestionservice.domain.model.GatewayType;
import br.projeto.ingestionservice.domain.model.IncomingTransaction;
import org.springframework.data.jpa.repository.JpaRepository;

public interface IncomingTransactionRepository extends JpaRepository<IncomingTransaction, Long> {

    boolean existsByGatewayNameAndExternalTransactionId(GatewayType gatewayName, String externalTransactionId);
}

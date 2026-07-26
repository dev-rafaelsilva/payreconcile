package br.projeto.ingestionservice.infrastructure.messaging;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@Slf4j
public class TransactionEventPublisher {

    private final RabbitTemplate rabbitTemplate;

    public void publish(TransactionReceivedEvent event){
        rabbitTemplate.convertAndSend(
                RabbitMQConfig.TRANSACTION_EXCHANGE,
                RabbitMQConfig.TRANSACTION_RECEIVED_ROUTING_KEY,
                event
        );

        log.info("Evento publicado: gateway={}, externalTransactionId={}",
                event.gatewayName(), event.externalTransactionId());
    }
}

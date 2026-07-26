package br.projeto.ingestionservice.infrastructure.messaging;

import org.springframework.amqp.core.*;
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitMQConfig {

    public static final String TRANSACTION_EXCHANGE = "transaction.exchange";
    public static final String TRANSACTION_RECEIVED_ROUTING_KEY = "transaction.received";

    public static final String RECONCILIATION_QUEUE = "reconciliation.transaction.received.queue";
    public static final String RECONCILIATION_DLQ = "reconciliation.transaction.received.dlq";
    public static final String DLX_EXCHANGE = "transaction.dlx";

    @Bean
    public TopicExchange transactionExchange() {
        return new TopicExchange(TRANSACTION_EXCHANGE);
    }

    @Bean
    public DirectExchange deadLetterExchange() {
        return new DirectExchange(DLX_EXCHANGE);
    }

    @Bean
    public Queue reconciliationDeadLetterQueue() {
        return QueueBuilder.durable(RECONCILIATION_DLQ).build();
    }

    @Bean
    public Binding dlqBinding() {
        return BindingBuilder
                .bind(reconciliationDeadLetterQueue())
                .to(deadLetterExchange())
                .with(RECONCILIATION_DLQ);
    }

    @Bean
    public Queue reconciliationQueue() {
        return QueueBuilder.durable(RECONCILIATION_QUEUE)
                .withArgument("x-dead-letter-exchange", DLX_EXCHANGE)
                .withArgument("x-dead-letter-routing-key", RECONCILIATION_DLQ)
                .build();
    }

    @Bean
    public Binding reconciliationBinding() {
        return BindingBuilder
                .bind(reconciliationQueue())
                .to(transactionExchange())
                .with(TRANSACTION_RECEIVED_ROUTING_KEY);
    }

    @Bean
    public MessageConverter jsonMessageConverter() {
        return new JacksonJsonMessageConverter();
    }
}
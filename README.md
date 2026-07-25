# PayReconcile

Sistema de microsserviços que concilia automaticamente as transações recebidas em múltiplos gateways de pagamento contra os pedidos internos de um e-commerce ou marketplace, sinalizando divergências antes que virem prejuízo.

```
POST /api/v1/webhooks/mercado_pago
{
  "externalTransactionId": "MP-98234571",
  "orderReference": "ORDER-4471",
  "amount": 349.90,
  "currency": "BRL",
  "status": "paid"
}

→ 202 Accepted
→ evento transaction.received publicado na fila de conciliação
```

## Por que isso importa

Um negócio que vende online recebe dinheiro por vários caminhos ao mesmo tempo — Mercado Pago, Stripe, Pix, boleto — e cada gateway tem seu próprio formato de webhook, sua própria taxa, seu próprio prazo de liquidação. Confirmar que cada real recebido corresponde a um pedido real, com o valor certo e a taxa certa, é trabalho manual em praticamente toda empresa que ainda não automatizou isso: alguém do financeiro abre uma planilha, exporta os extratos, cruza linha por linha.

Esse processo falha de formas específicas e caras. Um chargeback que o time comercial não viu porque ninguém olhou o extrato daquele dia. Uma taxa de gateway cobrada acima do combinado que passa despercebida por meses. Um pedido marcado como pago no e-commerce que na verdade nunca foi liquidado. Cada um desses casos é dinheiro que a empresa acha que tem e não tem, ou trabalho duplicado tentando descobrir o que aconteceu semanas depois.

O PayReconcile existe para fechar esse ciclo automaticamente: cada transação que chega de um gateway é capturada, normalizada e comparada contra o que era esperado, no momento em que acontece — não no fechamento do mês.

## Como o sistema funciona

O fluxo começa no `ingestion-service`, que expõe um endpoint de webhook por gateway. Quando uma transação chega — seja um pagamento aprovado, um chargeback ou um reembolso — o serviço a traduz para um formato interno único, independente de qual gateway a originou, e a persiste com uma garantia de idempotência: se o mesmo webhook chegar duas vezes (o que gateways fazem com frequência, como estratégia de retry deles), a segunda chegada é identificada e descartada, e nenhuma transação é contabilizada em duplicidade.

Depois de persistida, a transação é publicada como um evento em uma fila. Essa é uma escolha deliberada de arquitetura: o `ingestion-service` não chama diretamente o serviço de conciliação. Ele publica o que aconteceu e segue aceitando o próximo webhook. Isso significa que, se o serviço de conciliação estiver temporariamente fora do ar — em deploy, em manutenção, sob problema — o `ingestion-service` continua funcionando normalmente, e nenhum webhook é perdido. As mensagens ficam na fila esperando até que alguém as processe.

Do outro lado dessa fila está o serviço de conciliação, responsável por pegar cada transação recebida e compará-la contra o pedido interno correspondente. Ele decide se os dois batem, se há uma diferença de valor fora da tolerância aceitável, ou se o pedido esperado simplesmente não existe no sistema — um sinal de que algo está errado em algum outro ponto do processo, não necessariamente no pagamento em si. Quando uma dessas divergências é encontrada, um novo evento é disparado, e um terceiro serviço cuida de notificar o time responsável e manter um relatório consultável de tudo que precisa de atenção humana.

Cada um desses serviços é dono do seu próprio banco de dados. Nenhum lê ou escreve diretamente no banco do outro — a única forma de comunicação entre eles é através de eventos. Essa separação tem um custo: não existe uma transação única que garanta que tudo aconteceu de forma atômica do início ao fim, então o sistema como um todo opera sob consistência eventual — no pior caso, existe uma pequena janela de tempo em que uma transação já foi recebida mas ainda não foi conciliada. Em troca, cada serviço pode ser desenvolvido, testado, escalado e implantado de forma independente, e uma falha isolada em um deles não derruba o restante do sistema.

## Arquitetura

```
                    Gateways de pagamento
              (Mercado Pago, Stripe, Pix, boleto)
                            │
                            │ webhook HTTP
                            ▼
                 ┌─────────────────────┐
                 │  ingestion-service    │   MySQL
                 │  ------------------   │◄──(schema próprio)
                 │  recebe, normaliza,   │
                 │  garante idempotência │
                 └──────────┬───────────┘
                            │ publica evento
                            │ transaction.received
                            ▼
                   ┌──────────────────┐
                   │     RabbitMQ       │
                   │  (fila durável,    │
                   │   com dead-letter  │
                   │   queue própria)   │
                   └────────┬──────────┘
                            │ consome
                            ▼
                 ┌─────────────────────┐
                 │ reconciliation-       │   MySQL
                 │ service                │◄──(schema próprio)
                 │ ------------------     │
                 │ compara transação vs   │
                 │ pedido interno,        │
                 │ classifica o resultado │
                 └──────────┬───────────┘
                            │ publica evento
                            │ discrepancy.detected
                            │ (só quando há divergência)
                            ▼
                 ┌─────────────────────┐
                 │  alerting-service      │   MySQL
                 │  ------------------     │◄──(schema próprio)
                 │  notifica o time        │
                 │  financeiro, mantém     │
                 │  relatório consultável  │
                 └─────────────────────┘
```

Um detalhe da fila que vale explicar: ela tem uma dead-letter queue configurada. Se uma mensagem chegar ao `reconciliation-service` e o processamento falhar repetidamente — por um bug, por uma inconsistência de dado, por qualquer motivo — ela não fica travando a fila principal indefinidamente nem é descartada silenciosamente. Ela é desviada para uma fila separada, onde pode ser inspecionada e reprocessada manualmente depois que a causa for corrigida. Sem isso, uma única mensagem problemática poderia travar o processamento de todas as transações que vêm atrás dela.

## Estado atual

O `ingestion-service` está implementado e operacional: recebe webhooks, normaliza por gateway, garante idempotência em duas camadas — uma checagem na aplicação e uma constraint única no banco, para cobrir o caso de dois webhooks idênticos chegando ao mesmo tempo — e publica o evento de transação recebida.

O `reconciliation-service` e o `alerting-service` ainda não existem como código; a fila e a estrutura de mensageria que eles vão consumir já estão declaradas e funcionando, esperando por eles.

## Stack

Java 21 e Spring Boot para os serviços, MySQL como banco de cada um, RabbitMQ como broker de eventos entre eles, Docker para empacotar e rodar tudo localmente de forma reprodutível.

## Rodando localmente

```bash
git clone https://github.com/dev-rafaelsilva/payreconcile.git
cd payreconcile/ingestion-service

cp .env.example .env
docker compose up -d
./mvnw spring-boot:run
```

O serviço sobe na porta `8081`. O painel do RabbitMQ fica disponível em `http://localhost:15672`, onde dá para acompanhar as mensagens chegando na fila de conciliação em tempo real.

---

**Autor:** Rafael Silva — [GitHub](https://github.com/dev-rafaelsilva) · [LinkedIn](https://linkedin.com/in/dev-rafaelsilva)

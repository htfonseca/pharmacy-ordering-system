package pharmacy.config

import org.springframework.amqp.core.Declarables
import org.springframework.amqp.core.QueueBuilder
import org.springframework.amqp.rabbit.config.RetryInterceptorBuilder
import org.springframework.amqp.rabbit.config.SimpleRabbitListenerContainerFactory
import org.springframework.amqp.rabbit.connection.ConnectionFactory
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import pharmacy.messaging.model.Queues

@Configuration
class RabbitConfiguration {

    @Bean
    fun queues(): Declarables {
        val workQueues = listOf(Queues.INVENTORY, Queues.PHARMACIST, Queues.PACKAGING, Queues.PICKUP).map {
            QueueBuilder.durable(it)
                .deadLetterExchange("")
                .deadLetterRoutingKey(Queues.DEAD_LETTER)
                .build()
        }
        return Declarables(workQueues + QueueBuilder.durable(Queues.DEAD_LETTER).build())
    }

    /**
     * There is nowhere to send a message that fails in the dead-letter queue, so it is retried until it
     * works. That matters when the database is down, which is often why the message failed to begin with.
     */
    @Bean
    fun deadLetterContainerFactory(connectionFactory: ConnectionFactory) =
        SimpleRabbitListenerContainerFactory().apply {
            setConnectionFactory(connectionFactory)
            setAdviceChain(
                RetryInterceptorBuilder.stateless()
                    .maxRetries(Int.MAX_VALUE)
                    .backOffOptions(1_000, 2.0, 30_000)
                    .build(),
            )
        }
}

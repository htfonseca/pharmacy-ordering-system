package pharmacy.messaging.service

import org.slf4j.LoggerFactory
import org.springframework.amqp.rabbit.connection.CorrelationData
import org.springframework.amqp.rabbit.core.RabbitTemplate
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Propagation
import org.springframework.transaction.annotation.Transactional
import pharmacy.messaging.model.OutboxMessage
import pharmacy.messaging.repository.OutboxRepository
import java.util.UUID
import java.util.concurrent.TimeUnit

@Service
class OutboxService(private val outbox: OutboxRepository, private val rabbit: RabbitTemplate) {

    private val log = LoggerFactory.getLogger(javaClass)

    /** Has to be called in the transaction that makes the change the message is about. */
    @Transactional(propagation = Propagation.MANDATORY)
    fun add(queue: String, prescriptionId: UUID) {
        outbox.save(OutboxMessage(queue, prescriptionId))
    }

    /**
     * If the application stops between sending a message and deleting it, the message is sent again.
     * Consumers therefore have to ignore duplicates.
     */
    @Scheduled(fixedDelay = 500)
    @Transactional
    fun sendPending() {
        for (message in outbox.lockNextBatch()) {
            try {
                send(message)
            } catch (e: Exception) {
                log.warn("RabbitMQ did not accept message {}, will try again: {}", message.id, e.toString())
                return
            }
            outbox.delete(message)
        }
    }

    private fun send(message: OutboxMessage) {
        val correlation = CorrelationData()
        rabbit.convertAndSend("", message.queue, message.prescriptionId.toString(), correlation)
        val confirm = correlation.future.get(5, TimeUnit.SECONDS)
        check(confirm.ack) { "rejected: ${confirm.reason}" }
        check(correlation.returned == null) { "queue ${message.queue} does not exist" }
    }
}

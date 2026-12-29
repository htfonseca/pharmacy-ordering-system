package pharmacy.prescription.listener

import org.slf4j.LoggerFactory
import org.springframework.amqp.core.Message
import org.springframework.amqp.rabbit.annotation.RabbitListener
import org.springframework.stereotype.Component
import pharmacy.messaging.model.Queues
import pharmacy.prescription.service.PrescriptionNotFound
import pharmacy.prescription.service.PrescriptionService
import java.util.UUID

/** If a step throws, it is retried and then sent to the dead-letter queue (see application.yaml). */
@Component
class PrescriptionListeners(private val service: PrescriptionService) {

    private val log = LoggerFactory.getLogger(javaClass)

    @RabbitListener(queues = [Queues.INVENTORY])
    fun inventory(id: UUID) = service.checkInventory(id)

    @RabbitListener(queues = [Queues.PHARMACIST])
    fun pharmacist(id: UUID) = service.arriveAtPharmacist(id)

    @RabbitListener(queues = [Queues.PACKAGING])
    fun packaging(id: UUID) = service.arriveAtPackaging(id)

    @RabbitListener(queues = [Queues.PICKUP])
    fun pickup(id: UUID) = service.arriveAtCounter(id)

    @RabbitListener(queues = [Queues.DEAD_LETTER], containerFactory = "deadLetterContainerFactory")
    fun deadLetter(message: Message) {
        val body = String(message.body)
        val failedQueue = message.messageProperties.headers["x-first-death-queue"]?.toString()
        log.error("Message '{}' from {} could not be processed", body, failedQueue)
        try {
            service.markNeedsAttention(UUID.fromString(body), failedQueue)
        } catch (e: IllegalArgumentException) {
            log.error("Dropping it, because it is not a prescription id")
        } catch (e: PrescriptionNotFound) {
            log.error("Dropping it, because the prescription does not exist")
        }
    }
}

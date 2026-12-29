package pharmacy.prescription.service

import org.assertj.core.api.Assertions.assertThat
import org.awaitility.Awaitility.await
import org.junit.jupiter.api.Test
import org.mockito.ArgumentMatchers.anyMap
import org.mockito.Mockito.doCallRealMethod
import org.mockito.Mockito.doThrow
import org.springframework.amqp.rabbit.core.RabbitTemplate
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.context.annotation.Import
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean
import org.testcontainers.rabbitmq.RabbitMQContainer
import pharmacy.config.ContainersConfiguration
import pharmacy.inventory.service.InventoryService
import pharmacy.messaging.model.Queues
import pharmacy.messaging.repository.OutboxRepository
import pharmacy.prescription.model.Status
import java.time.Duration
import java.util.UUID

@SpringBootTest
@Import(ContainersConfiguration::class)
class FailureTest(
    @Autowired val service: PrescriptionService,
    @Autowired val outbox: OutboxRepository,
    @Autowired val rabbit: RabbitTemplate,
    @Autowired val rabbitContainer: RabbitMQContainer,
) {
    @MockitoSpyBean
    lateinit var inventory: InventoryService

    @Test
    fun `a prescription handed in while RabbitMQ is down continues when it is back`() {
        rabbitContainer.execInContainer("rabbitmqctl", "stop_app")
        val id = try {
            submit().also {
                Thread.sleep(2_000) // several attempts to send the message
                assertThat(service.get(it).status).isEqualTo(Status.RECEIVED)
                assertThat(outbox.count()).isEqualTo(1)
            }
        } finally {
            rabbitContainer.execInContainer("rabbitmqctl", "start_app")
        }

        awaitUntil { service.get(id).status == Status.AWAITING_APPROVAL }
        assertThat(outbox.count()).isZero()
    }

    @Test
    fun `a step that keeps failing is flagged, and works after a retry`() {
        doThrow(IllegalStateException("Broken on purpose")).`when`(inventory).reserve(anyMap())
        val id = submit()

        awaitUntil { service.get(id).needsAttention }
        assertThat(service.get(id).status).isEqualTo(Status.RECEIVED)

        doCallRealMethod().`when`(inventory).reserve(anyMap())
        service.retry(id)

        awaitUntil { service.get(id).status == Status.AWAITING_APPROVAL }
        assertThat(service.get(id).needsAttention).isFalse()
    }

    @Test
    fun `a message that makes no sense does not block the others`() {
        rabbit.convertAndSend(Queues.INVENTORY, "not an id")
        rabbit.convertAndSend(Queues.INVENTORY, UUID.randomUUID().toString())
        val id = submit()

        awaitUntil { service.get(id).status == Status.AWAITING_APPROVAL }
        awaitUntil { rabbit.execute { it.messageCount(Queues.DEAD_LETTER) } == 0L }
    }

    private fun submit() = service.submit("Ana Silva", "Dr. Costa", mapOf(1L to 1)).id

    private fun awaitUntil(condition: () -> Boolean) = await().atMost(Duration.ofSeconds(40)).until(condition)
}

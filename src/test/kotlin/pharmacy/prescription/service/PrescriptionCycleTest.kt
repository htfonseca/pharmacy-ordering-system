package pharmacy.prescription.service

import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.awaitility.Awaitility.await
import org.junit.jupiter.api.Test
import org.springframework.amqp.rabbit.core.RabbitTemplate
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.context.annotation.Import
import org.springframework.data.repository.findByIdOrNull
import pharmacy.config.ContainersConfiguration
import pharmacy.inventory.repository.MedicationRepository
import pharmacy.messaging.model.Queues
import pharmacy.prescription.model.Status
import java.time.Duration
import java.util.UUID

private const val AMOXICILLIN = 1L
private const val IBUPROFEN = 2L
private const val LISINOPRIL = 3L
private const val CETIRIZINE = 6L
private const val SALBUTAMOL = 7L

@SpringBootTest
@Import(ContainersConfiguration::class)
class PrescriptionCycleTest(
    @Autowired val service: PrescriptionService,
    @Autowired val medications: MedicationRepository,
    @Autowired val rabbit: RabbitTemplate,
) {
    @Test
    fun `a prescription goes from the patient to the counter`() {
        val id = submit(AMOXICILLIN to 2)

        awaitStatus(id, Status.AWAITING_APPROVAL)
        assertThat(stock(AMOXICILLIN)).isEqualTo(98)

        service.approve(id)
        awaitStatus(id, Status.PACKAGING)
        service.pack(id)
        awaitStatus(id, Status.AT_COUNTER)
        service.call(id)
        service.collect(id)

        assertThat(service.get(id).status).isEqualTo(Status.COLLECTED)
        assertThat(stock(AMOXICILLIN)).isEqualTo(98)
    }

    @Test
    fun `nothing is reserved when one of the medicines is out of stock`() {
        val id = submit(IBUPROFEN to 1, SALBUTAMOL to 1)

        awaitStatus(id, Status.OUT_OF_STOCK)

        assertThat(service.get(id).note).isEqualTo("Not enough in stock: Salbutamol")
        assertThat(stock(IBUPROFEN)).isEqualTo(100)
    }

    @Test
    fun `two patients cannot get the same last packs`() {
        val ids = listOf(submit(CETIRIZINE to 2), submit(CETIRIZINE to 2))

        await().atMost(Duration.ofSeconds(10)).untilAsserted {
            assertThat(ids.map { service.get(it).status })
                .containsExactlyInAnyOrder(Status.AWAITING_APPROVAL, Status.OUT_OF_STOCK)
        }
        assertThat(stock(CETIRIZINE)).isZero()
    }

    @Test
    fun `a rejection tells the patient why and puts the medicine back`() {
        val id = submit(LISINOPRIL to 5)
        awaitStatus(id, Status.AWAITING_APPROVAL)
        assertThat(stock(LISINOPRIL)).isEqualTo(95)

        service.reject(id, "The dose is not clear")

        assertThat(service.get(id).status).isEqualTo(Status.REJECTED)
        assertThat(service.get(id).note).isEqualTo("The dose is not clear")
        assertThat(stock(LISINOPRIL)).isEqualTo(100)
    }

    @Test
    fun `a message delivered twice reserves the stock once`() {
        val metformin = 4L
        val id = submit(metformin to 3)
        awaitStatus(id, Status.AWAITING_APPROVAL)

        rabbit.convertAndSend(Queues.INVENTORY, id.toString())
        // One consumer handles the queue in order, so once this one is done, so is the duplicate.
        awaitStatus(submit(metformin to 1), Status.AWAITING_APPROVAL)

        assertThat(service.get(id).status).isEqualTo(Status.AWAITING_APPROVAL)
        assertThat(stock(metformin)).isEqualTo(96)
    }

    @Test
    fun `a step cannot be skipped or done twice`() {
        val id = submit(5L to 1)
        awaitStatus(id, Status.AWAITING_APPROVAL)

        assertThatThrownBy { service.pack(id) }.isInstanceOf(WrongStatus::class.java)
        service.approve(id)
        assertThatThrownBy { service.approve(id) }.isInstanceOf(WrongStatus::class.java)
    }

    private fun submit(vararg quantities: Pair<Long, Int>): UUID =
        service.submit("Ana Silva", "Dr. Costa", mapOf(*quantities)).id

    private fun stock(id: Long) = medications.findByIdOrNull(id)!!.stock

    private fun awaitStatus(id: UUID, status: Status) =
        await().atMost(Duration.ofSeconds(10)).untilAsserted {
            assertThat(service.get(id).status).isEqualTo(status)
        }
}

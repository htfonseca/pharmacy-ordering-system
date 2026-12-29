package pharmacy.prescription.service

import org.slf4j.LoggerFactory
import org.springframework.context.ApplicationEventPublisher
import org.springframework.data.repository.findByIdOrNull
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import pharmacy.inventory.service.InventoryService
import pharmacy.messaging.service.OutboxService
import pharmacy.prescription.model.Prescription
import pharmacy.prescription.model.PrescriptionItem
import pharmacy.prescription.model.Status
import pharmacy.prescription.repository.PrescriptionRepository
import java.time.Instant
import java.util.UUID

@Service
@Transactional
class PrescriptionService(
    private val prescriptions: PrescriptionRepository,
    private val inventory: InventoryService,
    private val outbox: OutboxService,
    private val events: ApplicationEventPublisher,
) {
    private val log = LoggerFactory.getLogger(javaClass)

    fun get(id: UUID): Prescription = prescriptions.findByIdOrNull(id) ?: throw PrescriptionNotFound(id)

    fun findUnfinished(): List<Prescription> = prescriptions.findByStatusNotInOrderByCreatedAt(Status.FINAL)

    /** @param quantities how many packs of each medication, by medication id */
    fun submit(patientName: String, prescribedBy: String, quantities: Map<Long, Int>): Prescription {
        val medications = inventory.findAll().associateBy { it.id }
        val items = quantities.map { (id, quantity) ->
            val medication = medications[id] ?: throw UnknownMedication(id)
            PrescriptionItem(id, medication.name, quantity)
        }
        val prescription =
            prescriptions.save(Prescription(prescriptions.nextTicketNumber(), patientName, prescribedBy, items))
        moveTo(prescription, Status.RECEIVED)
        return prescription
    }

    // Steps done by the system, when a message arrives.

    fun checkInventory(id: UUID) = onArrival(id, Status.RECEIVED) {
        val missing = inventory.reserve(it.quantities)
        if (missing.isEmpty()) {
            moveTo(it, Status.STOCK_RESERVED)
        } else {
            it.note = "Not enough in stock: ${missing.joinToString()}"
            moveTo(it, Status.OUT_OF_STOCK)
        }
    }

    fun arriveAtPharmacist(id: UUID) =
        onArrival(id, Status.STOCK_RESERVED) { moveTo(it, Status.AWAITING_APPROVAL) }

    fun arriveAtPackaging(id: UUID) =
        onArrival(id, Status.APPROVED) { moveTo(it, Status.PACKAGING) }

    fun arriveAtCounter(id: UUID) =
        onArrival(id, Status.PACKED) { moveTo(it, Status.AT_COUNTER) }

    /** Called when the message that should have moved the prescription on ended in the dead-letter queue. */
    fun markNeedsAttention(id: UUID, failedQueue: String?) {
        val prescription = get(id)
        if (prescription.status.queue == failedQueue) {
            prescription.needsAttention = true
            changed(prescription)
        }
    }

    // Steps done by the staff.

    fun approve(id: UUID) = moveTo(getIn(id, Status.AWAITING_APPROVAL), Status.APPROVED)

    fun reject(id: UUID, reason: String) {
        val prescription = getIn(id, Status.AWAITING_APPROVAL)
        inventory.release(prescription.quantities)
        prescription.note = reason
        moveTo(prescription, Status.REJECTED)
    }

    fun pack(id: UUID) = moveTo(getIn(id, Status.PACKAGING), Status.PACKED)

    fun call(id: UUID) = moveTo(getIn(id, Status.AT_COUNTER), Status.CALLED)

    fun collect(id: UUID) = moveTo(getIn(id, Status.CALLED), Status.COLLECTED)

    /** Sends the failed message again. */
    fun retry(id: UUID) {
        val prescription = get(id)
        if (!prescription.needsAttention) throw WrongStatus("${prescription.ticket} does not need a retry")
        moveTo(prescription, prescription.status)
    }

    /** RabbitMQ can deliver a message twice. The second time the status has already changed, so nothing happens. */
    private fun onArrival(id: UUID, expected: Status, step: (Prescription) -> Unit) {
        val prescription = get(id)
        if (prescription.status == expected) {
            step(prescription)
        } else {
            log.info("Ignoring a duplicate message: {} is already {}", id, prescription.status)
        }
    }

    private fun getIn(id: UUID, expected: Status): Prescription {
        val prescription = get(id)
        if (prescription.status != expected) {
            throw WrongStatus("${prescription.ticket} is ${prescription.status}, not $expected")
        }
        return prescription
    }

    private fun moveTo(prescription: Prescription, status: Status) {
        prescription.status = status
        prescription.needsAttention = false
        status.queue?.let { outbox.add(it, prescription.id) }
        changed(prescription)
    }

    private fun changed(prescription: Prescription) {
        prescription.updatedAt = Instant.now()
        events.publishEvent(PrescriptionChanged(prescription.id))
    }
}

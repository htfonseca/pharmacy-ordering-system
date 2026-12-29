package pharmacy.prescription.model

import pharmacy.messaging.model.Queues

/**
 * Where a prescription is. A status with a [queue] means the prescription is on its way to the next
 * stage through that queue. The others wait for a person, or are final.
 */
enum class Status(val queue: String? = null) {
    RECEIVED(Queues.INVENTORY),
    STOCK_RESERVED(Queues.PHARMACIST),
    AWAITING_APPROVAL,
    APPROVED(Queues.PACKAGING),
    PACKAGING,
    PACKED(Queues.PICKUP),
    AT_COUNTER,
    CALLED,

    COLLECTED,
    OUT_OF_STOCK,
    REJECTED;

    companion object {
        val FINAL = setOf(COLLECTED, OUT_OF_STOCK, REJECTED)
    }
}

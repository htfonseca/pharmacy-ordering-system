package pharmacy.messaging.model

/** Every message is just a prescription id. The prescription itself is always read from the database. */
object Queues {
    const val INVENTORY = "prescriptions.inventory"
    const val PHARMACIST = "prescriptions.pharmacist"
    const val PACKAGING = "prescriptions.packaging"
    const val PICKUP = "prescriptions.pickup"
    const val DEAD_LETTER = "prescriptions.dead-letter"
}

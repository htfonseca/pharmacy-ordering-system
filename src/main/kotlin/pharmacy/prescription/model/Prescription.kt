package pharmacy.prescription.model

import jakarta.persistence.CollectionTable
import jakarta.persistence.ElementCollection
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.FetchType
import jakarta.persistence.Id
import jakarta.persistence.JoinColumn
import jakarta.persistence.Version
import java.time.Instant
import java.util.UUID

@Entity
class Prescription(
    val ticketNumber: Int,
    val patientName: String,
    val prescribedBy: String,

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "prescription_item", joinColumns = [JoinColumn(name = "prescription_id")])
    val items: List<PrescriptionItem>,
) {
    /** Random, because anyone who has it can follow the prescription. */
    @Id
    val id: UUID = UUID.randomUUID()

    @Enumerated(EnumType.STRING)
    var status: Status = Status.RECEIVED

    /** Why the prescription was stopped, in words the patient can read. */
    var note: String? = null

    /** The system could not process it and a pharmacist has to step in. */
    var needsAttention: Boolean = false

    val createdAt: Instant = Instant.now()
    var updatedAt: Instant = createdAt

    /** If two people or messages change a prescription at the same time, the second one fails. */
    @Version
    var version: Long? = null

    /** What patients are called by, such as A-017. */
    val ticket: String get() = "A-%03d".format(ticketNumber)

    val quantities: Map<Long, Int> get() = items.associate { it.medicationId to it.quantity }
}

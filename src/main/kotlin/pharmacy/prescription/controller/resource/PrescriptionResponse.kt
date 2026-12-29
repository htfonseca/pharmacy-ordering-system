package pharmacy.prescription.controller.resource

import pharmacy.prescription.model.Status
import java.time.Instant
import java.util.UUID

data class PrescriptionResponse(
    val id: UUID,
    val ticket: String,
    val patientName: String,
    val prescribedBy: String,
    val items: List<Item>,
    val status: Status,
    val note: String?,
    val needsAttention: Boolean,
    val updatedAt: Instant,
) {
    data class Item(val name: String, val quantity: Int)
}

package pharmacy.prescription.model

import jakarta.persistence.Embeddable

@Embeddable
class PrescriptionItem(
    val medicationId: Long,
    val medicationName: String,
    val quantity: Int,
)

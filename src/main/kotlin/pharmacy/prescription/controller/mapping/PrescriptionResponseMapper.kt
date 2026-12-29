package pharmacy.prescription.controller.mapping

import pharmacy.prescription.controller.resource.PrescriptionResponse
import pharmacy.prescription.model.Prescription

fun Prescription.toResponse() = PrescriptionResponse(
    id = id,
    ticket = ticket,
    patientName = patientName,
    prescribedBy = prescribedBy,
    items = items.map { PrescriptionResponse.Item(it.medicationName, it.quantity) },
    status = status,
    note = note,
    needsAttention = needsAttention,
    updatedAt = updatedAt,
)

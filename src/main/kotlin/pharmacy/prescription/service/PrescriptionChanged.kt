package pharmacy.prescription.service

import java.util.UUID

/** Published whenever a prescription changes, so that the patient's page can be updated. */
data class PrescriptionChanged(val id: UUID)

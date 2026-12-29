package pharmacy.prescription.service

import java.util.UUID

class PrescriptionNotFound(id: UUID) : RuntimeException("There is no prescription $id")
class UnknownMedication(id: Long) : RuntimeException("There is no medication $id")
class WrongStatus(message: String) : RuntimeException(message)

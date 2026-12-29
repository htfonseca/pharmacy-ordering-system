package pharmacy.prescription.controller.resource

import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size

data class RejectRequest(@field:NotBlank @field:Size(max = 500) val reason: String)

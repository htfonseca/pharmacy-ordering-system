package pharmacy.prescription.controller.resource

import jakarta.validation.Valid
import jakarta.validation.constraints.Max
import jakarta.validation.constraints.Min
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.NotEmpty
import jakarta.validation.constraints.Size

data class SubmitRequest(
    @field:NotBlank @field:Size(max = 100) val patientName: String,
    @field:NotBlank @field:Size(max = 100) val prescribedBy: String,
    @field:NotEmpty @field:Size(max = 20) @field:Valid val items: List<Item>,
) {
    data class Item(val medicationId: Long, @field:Min(1) @field:Max(10) val quantity: Int)
}

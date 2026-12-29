package pharmacy.prescription.controller

import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController
import pharmacy.prescription.controller.mapping.toResponse
import pharmacy.prescription.controller.resource.PrescriptionResponse
import pharmacy.prescription.controller.resource.SubmitRequest
import pharmacy.prescription.service.PrescriptionService
import java.util.UUID

@RestController
@RequestMapping("/api/prescriptions")
class PatientController(private val service: PrescriptionService, private val updates: PrescriptionUpdates) {

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    fun submit(@Valid @RequestBody request: SubmitRequest): PrescriptionResponse {
        val quantities = request.items.groupingBy { it.medicationId }.fold(0) { sum, item -> sum + item.quantity }
        return service.submit(request.patientName.trim(), request.prescribedBy.trim(), quantities).toResponse()
    }

    @GetMapping("/{id}")
    fun get(@PathVariable id: UUID) = service.get(id).toResponse()

    @GetMapping("/{id}/updates", produces = [MediaType.TEXT_EVENT_STREAM_VALUE])
    fun updates(@PathVariable id: UUID) = updates.subscribe(id)
}

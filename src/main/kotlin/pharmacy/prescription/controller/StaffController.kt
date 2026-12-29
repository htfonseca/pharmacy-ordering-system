package pharmacy.prescription.controller

import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController
import pharmacy.prescription.controller.mapping.toResponse
import pharmacy.prescription.controller.resource.PrescriptionResponse
import pharmacy.prescription.controller.resource.RejectRequest
import pharmacy.prescription.service.PrescriptionService
import java.util.UUID

/** For pharmacists and packagers. There is no login yet, see the README. */
@RestController
@RequestMapping("/api/staff/prescriptions")
class StaffController(private val service: PrescriptionService) {

    @GetMapping
    fun unfinished(): List<PrescriptionResponse> = service.findUnfinished().map { it.toResponse() }

    @PostMapping("/{id}/approve")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun approve(@PathVariable id: UUID) = service.approve(id)

    @PostMapping("/{id}/reject")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun reject(@PathVariable id: UUID, @Valid @RequestBody request: RejectRequest) =
        service.reject(id, request.reason.trim())

    @PostMapping("/{id}/pack")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun pack(@PathVariable id: UUID) = service.pack(id)

    @PostMapping("/{id}/call")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun call(@PathVariable id: UUID) = service.call(id)

    @PostMapping("/{id}/collect")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun collect(@PathVariable id: UUID) = service.collect(id)

    @PostMapping("/{id}/retry")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun retry(@PathVariable id: UUID) = service.retry(id)
}

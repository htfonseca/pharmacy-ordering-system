package pharmacy.inventory.controller

import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RestController
import pharmacy.inventory.controller.resource.MedicationResponse
import pharmacy.inventory.service.InventoryService

@RestController
class MedicationController(private val inventory: InventoryService) {

    /** The stock is left out, because this list is shown to patients. */
    @GetMapping("/api/medications")
    fun list(): List<MedicationResponse> =
        inventory.findAll().map { MedicationResponse(it.id, it.name, it.category) }
}

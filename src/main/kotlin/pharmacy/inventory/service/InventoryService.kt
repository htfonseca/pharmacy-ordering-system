package pharmacy.inventory.service

import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import pharmacy.inventory.model.Medication
import pharmacy.inventory.repository.MedicationRepository

@Service
class InventoryService(private val medications: MedicationRepository) {

    fun findAll(): List<Medication> = medications.findAllByOrderByName()

    /**
     * Reserves all the quantities (by medication id), or none of them.
     *
     * @return the names of the medications without enough stock, empty if everything was reserved
     */
    @Transactional
    fun reserve(quantities: Map<Long, Int>): List<String> {
        val requested = medications.findByIdInOrderById(quantities.keys)
        val missing = requested.filter { it.stock < quantities.getValue(it.id) }
        if (missing.isEmpty()) {
            requested.forEach { it.stock -= quantities.getValue(it.id) }
        }
        return missing.map { it.name }
    }

    @Transactional
    fun release(quantities: Map<Long, Int>) {
        medications.findByIdInOrderById(quantities.keys)
            .forEach { it.stock += quantities.getValue(it.id) }
    }
}

package pharmacy.inventory.repository

import jakarta.persistence.LockModeType
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Lock
import pharmacy.inventory.model.Medication

interface MedicationRepository : JpaRepository<Medication, Long> {

    fun findAllByOrderByName(): List<Medication>

    /** Locks the rows until the transaction ends. The fixed order prevents deadlocks. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    fun findByIdInOrderById(ids: Collection<Long>): List<Medication>
}

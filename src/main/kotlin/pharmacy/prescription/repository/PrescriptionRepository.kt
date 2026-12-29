package pharmacy.prescription.repository

import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import pharmacy.prescription.model.Prescription
import pharmacy.prescription.model.Status
import java.util.UUID

interface PrescriptionRepository : JpaRepository<Prescription, UUID> {

    @Query("SELECT nextval('ticket_number')", nativeQuery = true)
    fun nextTicketNumber(): Int

    fun findByStatusNotInOrderByCreatedAt(statuses: Collection<Status>): List<Prescription>
}

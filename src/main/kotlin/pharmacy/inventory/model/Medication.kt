package pharmacy.inventory.model

import jakarta.persistence.Entity
import jakarta.persistence.Id

@Entity
class Medication(
    @Id val id: Long,
    val name: String,
    val category: String,
    var stock: Int,
)

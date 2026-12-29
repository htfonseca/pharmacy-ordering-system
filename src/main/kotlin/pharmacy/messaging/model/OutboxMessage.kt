package pharmacy.messaging.model

import jakarta.persistence.Entity
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import java.util.UUID

/**
 * A message waiting to be sent. It is saved in the same transaction as the change it announces, so
 * either both happen or neither does, even if RabbitMQ is down.
 */
@Entity
class OutboxMessage(
    val queue: String,
    val prescriptionId: UUID,
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) val id: Long? = null,
)

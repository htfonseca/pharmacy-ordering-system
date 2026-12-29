package pharmacy.messaging.repository

import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import pharmacy.messaging.model.OutboxMessage

interface OutboxRepository : JpaRepository<OutboxMessage, Long> {

    /** Skips rows locked by another instance of the application, so each message has one sender. */
    @Query("SELECT * FROM outbox_message ORDER BY id LIMIT 50 FOR UPDATE SKIP LOCKED", nativeQuery = true)
    fun lockNextBatch(): List<OutboxMessage>
}

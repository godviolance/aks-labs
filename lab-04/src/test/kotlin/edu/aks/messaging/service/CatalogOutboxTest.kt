package edu.aks.messaging.service

import edu.aks.catalog.model.CatalogChange
import edu.aks.catalog.model.ChangeOperation
import edu.aks.catalog.model.EntityType
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.jdbc.datasource.SingleConnectionDataSource
import org.springframework.jms.core.JmsTemplate
import org.springframework.jms.core.MessageCreator
import java.time.Instant
import java.util.UUID

class CatalogOutboxTest {
    @Test fun `publish a change once and remove it from the outbox`() {
        val destinations = mutableListOf<String>()
        val jms = object : JmsTemplate() {
            override fun send(destinationName: String, messageCreator: MessageCreator) {
                destinations.add(destinationName)
            }
        }
        SingleConnectionDataSource("jdbc:h2:mem:;MODE=PostgreSQL", true).use { source ->
            val db = JdbcTemplate(source)
            db.execute("CREATE TABLE catalog_outbox(event_id UUID PRIMARY KEY, occurred_at TIMESTAMP WITH TIME ZONE, payload TEXT)")
            val outbox = CatalogOutbox(db, jms, CatalogMessageCodec())
            outbox.storeChange(CatalogChange(UUID.randomUUID(), Instant.now(), ChangeOperation.DELETE,
                EntityType.COURSE, 1, mapOf("title" to "JMS", "description" to "")))

            outbox.publishPendingChanges()
            outbox.publishPendingChanges()

            assertEquals(listOf("catalog.changes"), destinations)
            assertEquals(0, db.queryForObject("SELECT count(*) FROM catalog_outbox", Int::class.java))
        }
    }
}

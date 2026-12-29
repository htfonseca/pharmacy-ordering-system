package pharmacy.prescription.controller

import org.springframework.scheduling.annotation.Async
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Component
import org.springframework.transaction.event.TransactionalEventListener
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter
import pharmacy.prescription.controller.mapping.toResponse
import pharmacy.prescription.service.PrescriptionChanged
import pharmacy.prescription.service.PrescriptionService
import java.io.IOException
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/**
 * Pushes changes to the open patient pages with server-sent events. The pages are kept in memory, so
 * this works for one instance of the application.
 */
@Component
class PrescriptionUpdates(private val service: PrescriptionService) {

    private val pages = ConcurrentHashMap<SseEmitter, UUID>()

    /** Sends the current state at once, so a page that reconnects catches up on what it missed. */
    fun subscribe(id: UUID): SseEmitter {
        service.get(id) // fails if it does not exist
        val page = SseEmitter(0) // no timeout
        page.onCompletion { pages.remove(page) }
        page.onError { pages.remove(page) }
        pages[page] = id
        sendCurrentState(page, id)
        return page
    }

    /** Runs after the commit and in the background, so a slow page never holds up a queue. */
    @Async
    @TransactionalEventListener
    fun onChange(event: PrescriptionChanged) {
        pages.filterValues { it == event.id }.keys.forEach { sendCurrentState(it, event.id) }
    }

    /** Finds out which pages were closed, and stops proxies from closing quiet connections. */
    @Scheduled(fixedRate = 15_000)
    fun keepAlive() {
        pages.keys.forEach { page -> send(page, SseEmitter.event().comment("keep-alive")) }
    }

    /** Reading and sending under one lock means that the last thing a page receives is the latest state. */
    private fun sendCurrentState(page: SseEmitter, id: UUID) = synchronized(page) {
        send(page, SseEmitter.event().data(service.get(id).toResponse()))
    }

    private fun send(page: SseEmitter, event: SseEmitter.SseEventBuilder) {
        try {
            page.send(event)
        } catch (e: IOException) {
            pages.remove(page)
        } catch (e: IllegalStateException) {
            pages.remove(page) // already closed
        }
    }
}

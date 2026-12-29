package pharmacy.prescription.controller

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Timeout
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.web.server.LocalServerPort
import org.springframework.context.annotation.Import
import pharmacy.config.ContainersConfiguration
import pharmacy.prescription.service.PrescriptionService
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpRequest.BodyPublishers
import java.net.http.HttpResponse.BodyHandlers
import java.util.UUID

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(ContainersConfiguration::class)
class PatientApiTest(@LocalServerPort val port: Int, @Autowired val service: PrescriptionService) {

    private val http = HttpClient.newHttpClient()

    @Test
    @Timeout(20)
    fun `the patient's page receives every change until the number is called`() {
        val created = post("""{"patientName":"Ana","prescribedBy":"Dr. Costa","items":[{"medicationId":1,"quantity":1}]}""")
        assertThat(created.statusCode()).isEqualTo(201)
        val id = UUID.fromString(Regex("\"id\":\"([^\"]+)\"").find(created.body())!!.groupValues[1])

        val updates = http.send(request("/api/prescriptions/$id/updates").build(), BodyHandlers.ofLines())
        updates.body().use { lines ->
            val statuses = lines.iterator().asSequence().mapNotNull { STATUS.find(it)?.groupValues?.get(1) }.iterator()
            fun waitFor(status: String) {
                while (statuses.next() != status) Unit
            }
            waitFor("AWAITING_APPROVAL")
            service.approve(id)
            waitFor("PACKAGING")
            service.pack(id)
            waitFor("AT_COUNTER")
            service.call(id)
            waitFor("CALLED")
        }
    }

    @Test
    fun `incomplete prescriptions are refused`() {
        val refused = listOf(
            """{"patientName":" ","prescribedBy":"Dr. Costa","items":[{"medicationId":1,"quantity":1}]}""",
            """{"patientName":"Ana","prescribedBy":"Dr. Costa","items":[]}""",
            """{"patientName":"Ana","prescribedBy":"Dr. Costa","items":[{"medicationId":1,"quantity":0}]}""",
            """{"patientName":"Ana","prescribedBy":"Dr. Costa","items":[{"medicationId":999,"quantity":1}]}""",
        )
        assertThat(refused.map { post(it).statusCode() }).containsOnly(400)
    }

    @Test
    fun `an unknown prescription is not found`() {
        val path = "/api/prescriptions/${UUID.randomUUID()}"
        assertThat(get(path).statusCode()).isEqualTo(404)
        assertThat(get("$path/updates").statusCode()).isEqualTo(404)
    }

    private fun request(path: String) = HttpRequest.newBuilder(URI("http://localhost:$port$path"))

    private fun get(path: String) = http.send(request(path).build(), BodyHandlers.ofString())

    private fun post(json: String) = http.send(
        request("/api/prescriptions").header("Content-Type", "application/json").POST(BodyPublishers.ofString(json)).build(),
        BodyHandlers.ofString(),
    )

    private companion object {
        val STATUS = Regex("\"status\":\"([A-Z_]+)\"")
    }
}

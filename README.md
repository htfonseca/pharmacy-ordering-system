# Pharmacy

A prescription fulfilment system for a pharmacy. A patient hands in a prescription, gets a number and
follows the progress live on their phone until the number is called.

Built with Kotlin, Spring Boot, RabbitMQ and PostgreSQL.

| Document | What it covers |
|----------|----------------|
| This page | How to run it, the design, failure handling and what comes next |
| [docs/ASSUMPTIONS.md](docs/ASSUMPTIONS.md) | What the brief left open and what I assumed |
| [docs/AI_USAGE.md](docs/AI_USAGE.md) | How AI was used |

## Run it

You only need Git and Docker:

```bash
git clone https://github.com/htfonseca/pharmacy-ordering-system.git
cd pharmacy-ordering-system
docker compose up --build
```

| Page | Address |
|------|---------|
| Patient | <http://localhost:8080> |
| Pharmacist | <http://localhost:8080/pharmacist.html> |
| Packaging | <http://localhost:8080/packaging.html> |
| RabbitMQ (`pharmacy` / `pharmacy`) | <http://localhost:15672> |
| Health | <http://localhost:8080/actuator/health> |

To stop it and delete the data:

```bash
docker compose down -v
```

### Try it

1. Open the patient page next to the two staff pages. Hand in a prescription for Amoxicillin.
2. On the pharmacist page, click **Approve**. On the packaging page, click **Packed**. Back on the
   pharmacist page, click **Call number**. The patient page follows along without a reload.
3. Hand in a prescription for Salbutamol, which is out of stock, or reject one as the pharmacist.
4. Stop RabbitMQ with `docker compose stop rabbitmq` and hand in a prescription. It is accepted and
   waits. After `docker compose start rabbitmq` it continues by itself.

### Run the tests

This needs JDK 21, Maven and Docker, because the tests use a real PostgreSQL and RabbitMQ:

```bash
mvn test
```

| Test | What it shows |
|------|---------------|
| `PrescriptionCycleTest` | The full cycle, no stock, two patients wanting the last packs, rejection, duplicate messages |
| `FailureTest` | RabbitMQ going down, a step that keeps failing, messages that make no sense |
| `PatientApiTest` | Live updates over HTTP, and refusing incomplete prescriptions |
| `ArchitectureTest` | The structure below is respected |

## Design

It is one application. RabbitMQ carries a prescription from each stage to the next, and PostgreSQL
holds its status.

```mermaid
flowchart LR
    P[Patient page] -- hand in --> R[RECEIVED]
    R -- inventory queue --> S{In stock?}
    S -- no --> O[OUT_OF_STOCK]
    S -- yes, reserved --> SR[STOCK_RESERVED]
    SR -- pharmacist queue --> A[AWAITING_APPROVAL]
    A -- reject --> X[REJECTED]
    A -- approve --> AP[APPROVED]
    AP -- packaging queue --> K[PACKAGING]
    K -- packed --> PK[PACKED]
    PK -- pickup queue --> C[AT_COUNTER]
    C -- call number --> CA[CALLED]
    CA -- handed over --> D[COLLECTED]
```

`Status.kt` has the same picture in code: a status either has a queue, so the prescription is on its
way to the next stage, or it waits for a person, or it is final.

### Structure

The code is split by domain first, then by layer:

| Layer | `prescription` | `inventory` | `messaging` |
|-------|----------------|-------------|-------------|
| `controller` | The patient and staff endpoints and the live updates. The JSON is in `resource`, its mapper in `mapping` | The list of medications | None |
| `listener` | Receives the RabbitMQ messages | None | None |
| `service` | `PrescriptionService`, all the steps of the cycle | `InventoryService`, reserves and releases stock | `OutboxService`, saves messages and sends them |
| `repository` | Spring Data JPA interface | The same | The same |
| `model` | `Prescription`, also the database entity, and `Status` | `Medication` | `OutboxMessage` and the queue names |

Controllers and listeners only call services. `prescription` uses the other two domains through their
services, and they know nothing about prescriptions. The RabbitMQ setup is outside the domains, in
`config`. `ArchitectureTest` enforces these rules.

### Decisions

**The database holds the status and messages only hold an id.** A message says "look at this
prescription". There is never a second copy of the data that can disagree with the first.

**Waiting for a person happens in the database, not in a queue.** A pharmacist may take minutes and may
want to pick a prescription from a list. RabbitMQ hands messages out one after the other and times out
unconfirmed ones (after 30 minutes by default). So the listener only records that the prescription has
arrived, and the staff page shows it.

**One application, not one per stage.** The stages share one small model, and separate services would add
deployment and consistency work without helping the patient. The queues already separate the stages, so
one could be moved out later.

**No interfaces for the services.** Each one has a single implementation, so an interface would only
repeat its methods. One can be added when a second implementation appears.

**Server-sent events for the patient page.** Updates only go from server to patient. The browser
reconnects by itself, and the server then sends the current state, so nothing is missed. WebSockets would
add a second direction that nobody uses, and polling would be slower or cause more traffic.

**Plain HTML and JavaScript.** There is one patient screen with two views. No build step is needed.

## When something fails

| What fails | What happens | Who sees it |
|------------|--------------|-------------|
| Not enough stock | Nothing is reserved, not even the medicines that are available | The patient is told which medicine and asked to come to the counter |
| RabbitMQ is down | Messages wait in the `outbox_message` table and are sent when it is back | Pharmacist page, under "Moving between stages" |
| The application stops halfway through a step | The transaction is rolled back and RabbitMQ delivers the message again | Nobody, unless it takes long |
| A message is delivered twice | The status has already changed, so the second one is ignored | The log |
| A step keeps failing | After 3 attempts the message goes to the dead-letter queue and the prescription is flagged | The patient reads that it takes longer than usual. The pharmacist gets a **Retry** button |
| The database is down | Handing in fails within seconds and nothing is half saved. Messages that fail meanwhile are flagged once it is back | The patient is asked to try again or go to the counter |
| The patient loses the connection or reloads | The page says so, reconnects and catches up | The patient |
| Two staff members click at the same time | The first one wins and the second gets an error | The second staff member |

The key part is the **outbox**. Saving a status and sending a message are two systems, and either can
fail. So the message is saved in the same transaction as the status, and `OutboxService` sends it
afterwards, deleting it only when RabbitMQ has confirmed it. A message can be sent twice but is never
lost, and that is why every listener ignores duplicates.

## What I would do next

1. **Login for staff.** Anyone who can reach the staff pages can use them. This has to come before any
   real use.
2. **Several instances.** Live updates are kept in memory, so a patient connected to one instance would
   miss changes made by another. A RabbitMQ fanout exchange that tells every instance would solve it.
3. **Prescriptions that are never collected.** Their stock stays reserved for ever. They need a time
   limit and a cancel button.
4. **Handing in twice.** If the answer is lost on a bad connection and the patient tries again, there are
   two prescriptions. A key sent by the page would let the server recognise the second one.
5. **Monitoring.** An alert when the dead-letter queue is used or the outbox grows.
6. **Waiting time.** Show how many patients are ahead.

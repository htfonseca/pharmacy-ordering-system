package pharmacy.prescription.controller

import org.springframework.dao.DataAccessResourceFailureException
import org.springframework.dao.OptimisticLockingFailureException
import org.springframework.http.HttpStatus
import org.springframework.http.ProblemDetail
import org.springframework.transaction.CannotCreateTransactionException
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice
import pharmacy.prescription.service.PrescriptionNotFound
import pharmacy.prescription.service.UnknownMedication
import pharmacy.prescription.service.WrongStatus

@RestControllerAdvice
class ErrorHandler {

    @ExceptionHandler
    fun notFound(e: PrescriptionNotFound) = problem(HttpStatus.NOT_FOUND, e.message)

    @ExceptionHandler
    fun unknownMedication(e: UnknownMedication) = problem(HttpStatus.BAD_REQUEST, e.message)

    @ExceptionHandler
    fun wrongStatus(e: WrongStatus) = problem(HttpStatus.CONFLICT, e.message)

    @ExceptionHandler
    fun changedMeanwhile(e: OptimisticLockingFailureException) =
        problem(HttpStatus.CONFLICT, "Someone else just changed this prescription")

    @ExceptionHandler(CannotCreateTransactionException::class, DataAccessResourceFailureException::class)
    fun databaseDown() = problem(HttpStatus.SERVICE_UNAVAILABLE, "The database is not available")

    private fun problem(status: HttpStatus, detail: String?) = ProblemDetail.forStatusAndDetail(status, detail)
}

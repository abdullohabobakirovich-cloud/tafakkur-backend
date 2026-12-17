package com.tafakkur.backend.common

import org.slf4j.LoggerFactory
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.security.access.AccessDeniedException
import org.springframework.web.bind.MethodArgumentNotValidException
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice
import org.springframework.web.context.request.ServletWebRequest
import org.springframework.web.context.request.WebRequest
import java.time.Instant

data class ApiError(
    val timestamp: Instant = Instant.now(),
    val status: Int,
    val code: String,
    val message: String,
    val path: String
)

@RestControllerAdvice
class GlobalExceptionHandler {
    private val log = LoggerFactory.getLogger(javaClass)

    private fun path(request: WebRequest): String =
        (request as? ServletWebRequest)?.request?.requestURI ?: request.getDescription(false)

    @ExceptionHandler(ApiException::class)
    fun handleApi(ex: ApiException, request: WebRequest): ResponseEntity<ApiError> =
        ResponseEntity.status(ex.status).body(
            ApiError(status = ex.status.value(), code = ex.code, message = ex.message ?: "Xato", path = path(request))
        )

    @ExceptionHandler(MethodArgumentNotValidException::class)
    fun handleValidation(ex: MethodArgumentNotValidException, request: WebRequest): ResponseEntity<ApiError> {
        val msg = ex.bindingResult.fieldErrors.joinToString("; ") { "${it.field}: ${it.defaultMessage}" }
        return ResponseEntity.badRequest().body(
            ApiError(status = 400, code = "VALIDATION_ERROR", message = msg, path = path(request))
        )
    }

    @ExceptionHandler(AccessDeniedException::class)
    fun handleDenied(request: WebRequest): ResponseEntity<ApiError> =
        ResponseEntity.status(HttpStatus.FORBIDDEN).body(
            ApiError(status = 403, code = "FORBIDDEN", message = "Ruxsat yo'q", path = path(request))
        )

    @ExceptionHandler(Exception::class)
    fun handleOther(ex: Exception, request: WebRequest): ResponseEntity<ApiError> {
        log.error("Unhandled error: {}", ex.message, ex)
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(
            ApiError(status = 500, code = "INTERNAL_ERROR", message = "Ichki xato", path = path(request))
        )
    }
}

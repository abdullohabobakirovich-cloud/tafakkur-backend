package com.tafakkur.backend.common

import org.springframework.http.HttpStatus

class ApiException(
    val status: HttpStatus,
    val code: String,
    message: String
) : RuntimeException(message) {

    companion object {
        fun badRequest(code: String, message: String) = ApiException(HttpStatus.BAD_REQUEST, code, message)
        fun unauthorized(code: String = "UNAUTHORIZED", message: String = "Tizimga kiring") =
            ApiException(HttpStatus.UNAUTHORIZED, code, message)
        fun forbidden(message: String = "Ruxsat yo'q") =
            ApiException(HttpStatus.FORBIDDEN, "FORBIDDEN", message)
        fun notFound(code: String = "NOT_FOUND", message: String = "Topilmadi") =
            ApiException(HttpStatus.NOT_FOUND, code, message)
        fun conflict(code: String, message: String) = ApiException(HttpStatus.CONFLICT, code, message)
    }
}

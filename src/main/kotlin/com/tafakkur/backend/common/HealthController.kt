package com.tafakkur.backend.common

import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RestController
import java.time.Instant

@RestController
class HealthController {
    @GetMapping("/health")
    fun health() = mapOf(
        "status" to "UP",
        "service" to "tafakkur-backend",
        "time" to Instant.now().toString()
    )
}

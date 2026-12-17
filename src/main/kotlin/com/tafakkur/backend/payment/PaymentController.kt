package com.tafakkur.backend.payment

import jakarta.validation.Valid
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import java.util.UUID

@RestController
@RequestMapping("/api/v1/payments")
class PaymentController(private val service: PaymentService) {
    @PostMapping
    fun create(@Valid @RequestBody req: CreatePaymentRequest) = service.create(req)

    @PostMapping("/webhook/{provider}")
    fun webhook(@PathVariable provider: String, @RequestBody req: WebhookRequest) =
        service.webhook(provider, req)

    @GetMapping("/{id}")
    fun status(@PathVariable id: UUID) = service.status(id)
}

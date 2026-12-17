package com.tafakkur.backend.notification

import org.springframework.data.domain.PageRequest
import org.springframework.data.domain.Sort
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PatchMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import java.util.UUID

data class NotificationSettingsRequest(val newBookNotifications: Boolean)

@RestController
@RequestMapping("/api/v1/notifications")
class NotificationController(private val service: NotificationService) {
    @GetMapping
    fun list(
        @RequestParam(defaultValue = "0") page: Int,
        @RequestParam(defaultValue = "20") size: Int
    ) = service.list(
        PageRequest.of(page.coerceAtLeast(0), size.coerceIn(1, 100), Sort.by("createdAt").descending())
    )

    @GetMapping("/unread-count")
    fun unreadCount() = service.unreadCount()

    @PostMapping("/{id}/read")
    fun read(@PathVariable id: UUID) = service.markRead(id)

    @PostMapping("/read-all")
    fun readAll() = service.markAllRead()

    @DeleteMapping("/{id}")
    fun delete(@PathVariable id: UUID) = service.delete(id)

    @GetMapping("/settings")
    fun settings() = service.settings()

    @PatchMapping("/settings")
    fun saveSettings(@RequestBody req: NotificationSettingsRequest) = service.setEnabled(req.newBookNotifications)
}

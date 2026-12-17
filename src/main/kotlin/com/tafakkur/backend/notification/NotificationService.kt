package com.tafakkur.backend.notification

import com.tafakkur.backend.catalog.Book
import com.tafakkur.backend.common.ApiException
import com.tafakkur.backend.security.CurrentUser
import com.tafakkur.backend.user.UserRepository
import org.springframework.data.domain.Pageable
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

data class NotificationView(
    val id: UUID,
    val type: String,
    val title: String,
    val body: String?,
    val bookId: UUID?,
    val data: Map<String, Any>,
    val isRead: Boolean,
    val createdAt: String
)

/** Ilova ichidagi bildirishnomalar: yangi kitob qo'shilganda barcha obunachilarga xabar yaratadi. */
@Service
class NotificationService(
    private val notifications: NotificationRepository,
    private val users: UserRepository
) {
    /** Yangi kitob katalogga qo'shilganda chaqiriladi. */
    @Transactional
    fun notifyNewBook(book: Book): Int {
        val recipients = users.findNotificationRecipients()
        if (recipients.isEmpty()) return 0
        val items = recipients.map { user ->
            Notification(
                user = user,
                type = NotificationType.NEW_BOOK,
                title = "Yangi kitob: ${book.title}",
                body = "${book.author} — yangi kitob katalogga qo'shildi.",
                bookId = book.id,
                data = mutableMapOf(
                    "bookId" to book.id.toString(),
                    "title" to book.title,
                    "author" to book.author
                )
            )
        }
        notifications.saveAll(items)
        return items.size
    }

    /** Tizim xabari (keyinchalik premium, sovrin va boshqa hodisalar uchun). */
    @Transactional
    fun notifySystem(title: String, body: String?, data: Map<String, Any> = emptyMap()): Int {
        val recipients = users.findNotificationRecipients()
        if (recipients.isEmpty()) return 0
        notifications.saveAll(recipients.map { user ->
            Notification(
                user = user,
                type = NotificationType.SYSTEM,
                title = title,
                body = body,
                data = data.toMutableMap()
            )
        })
        return recipients.size
    }

    @Transactional(readOnly = true)
    fun list(pageable: Pageable): Map<String, Any> {
        val userId = CurrentUser.id()
        val page = notifications.findByUserIdOrderByCreatedAtDesc(userId, pageable)
        return mapOf(
            "content" to page.content.map { it.view() },
            "unreadCount" to notifications.countByUserIdAndIsReadFalse(userId),
            "page" to mapOf("size" to page.size, "number" to page.number, "totalElements" to page.totalElements, "totalPages" to page.totalPages)
        )
    }

    @Transactional(readOnly = true)
    fun unreadCount(): Map<String, Any> = mapOf(
        "unreadCount" to notifications.countByUserIdAndIsReadFalse(CurrentUser.id())
    )

    @Transactional
    fun markRead(id: UUID): Map<String, String> {
        val item = notifications.findById(id).orElseThrow { ApiException.notFound("NOTIFICATION_NOT_FOUND") }
        if (item.user.id != CurrentUser.id()) throw ApiException.forbidden()
        item.isRead = true
        return mapOf("status" to "ok")
    }

    @Transactional
    fun markAllRead(): Map<String, Any> = mapOf(
        "updated" to notifications.markAllRead(CurrentUser.id())
    )

    @Transactional
    fun delete(id: UUID): Map<String, String> {
        val item = notifications.findById(id).orElseThrow { ApiException.notFound("NOTIFICATION_NOT_FOUND") }
        if (item.user.id != CurrentUser.id()) throw ApiException.forbidden()
        notifications.delete(item)
        return mapOf("status" to "deleted")
    }

    @Transactional(readOnly = true)
    fun settings(): Map<String, Any> = mapOf(
        "newBookNotifications" to users.findById(CurrentUser.id())
            .orElseThrow { ApiException.notFound() }.newBookNotifications
    )

    @Transactional
    fun setEnabled(enabled: Boolean): Map<String, Any> {
        val user = users.findById(CurrentUser.id()).orElseThrow { ApiException.notFound() }
        user.newBookNotifications = enabled
        return mapOf("newBookNotifications" to enabled)
    }

    private fun Notification.view() = NotificationView(
        id = id,
        type = type.name,
        title = title,
        body = body,
        bookId = bookId,
        data = data,
        isRead = isRead,
        createdAt = createdAt.toString()
    )
}

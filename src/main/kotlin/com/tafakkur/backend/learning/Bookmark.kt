package com.tafakkur.backend.learning

import com.tafakkur.backend.catalog.Book
import com.tafakkur.backend.user.AppUser
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.FetchType
import jakarta.persistence.Id
import jakarta.persistence.JoinColumn
import jakarta.persistence.ManyToOne
import jakarta.persistence.Table
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.stereotype.Repository
import java.time.Instant
import java.util.UUID

enum class BookmarkKind { TEXT, AUDIO }

@Entity
@Table(name = "bookmarks")
class Bookmark(
    @Id var id: UUID = UUID.randomUUID(),

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id")
    var user: AppUser = AppUser(),

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "book_id")
    var book: Book = Book(),

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    var kind: BookmarkKind = BookmarkKind.TEXT,

    @Column(name = "position_value", nullable = false)
    var position: Long = 0,

    @Column(name = "page_no")
    var page: Int? = null,

    var note: String? = null,

    @Column(name = "created_at", nullable = false, updatable = false)
    var createdAt: Instant = Instant.now(),

    @Column(name = "updated_at", nullable = false)
    var updatedAt: Instant = Instant.now()
)

@Repository
interface BookmarkRepository : JpaRepository<Bookmark, UUID> {
    fun findByUserIdAndBookId(userId: UUID, bookId: UUID): List<Bookmark>
    fun findByUserIdAndBookIdAndKind(userId: UUID, bookId: UUID, kind: BookmarkKind): Bookmark?
    fun findByUserIdOrderByUpdatedAtDesc(userId: UUID): List<Bookmark>
}

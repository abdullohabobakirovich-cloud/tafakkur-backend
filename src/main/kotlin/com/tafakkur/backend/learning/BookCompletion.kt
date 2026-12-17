package com.tafakkur.backend.learning

import com.tafakkur.backend.catalog.Book
import com.tafakkur.backend.user.AppUser
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.FetchType
import jakarta.persistence.Id
import jakarta.persistence.JoinColumn
import jakarta.persistence.ManyToOne
import jakarta.persistence.Table
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.stereotype.Repository
import java.time.Instant
import java.util.UUID

@Entity
@Table(name = "book_completions")
class BookCompletion(
    @Id var id: UUID = UUID.randomUUID(),

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id")
    var user: AppUser = AppUser(),

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "book_id")
    var book: Book = Book(),

    @Column(name = "completed_at", nullable = false, updatable = false)
    var completedAt: Instant = Instant.now()
)

@Repository
interface BookCompletionRepository : JpaRepository<BookCompletion, UUID> {
    fun existsByUserIdAndBookId(userId: UUID, bookId: UUID): Boolean
    fun findByUserIdAndBookId(userId: UUID, bookId: UUID): BookCompletion?
}

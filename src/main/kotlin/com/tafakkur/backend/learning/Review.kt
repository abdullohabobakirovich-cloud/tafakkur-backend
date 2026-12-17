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
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.stereotype.Repository
import java.time.Instant
import java.util.UUID

@Entity
@Table(name = "book_reviews")
class BookReview(
    @Id var id: UUID = UUID.randomUUID(),

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id")
    var user: AppUser = AppUser(),

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "book_id")
    var book: Book = Book(),

    @Column(nullable = false)
    var rating: Int = 5,

    @Column(columnDefinition = "text")
    var comment: String? = null,

    @Column(name = "created_at", nullable = false, updatable = false)
    var createdAt: Instant = Instant.now(),

    @Column(name = "updated_at", nullable = false)
    var updatedAt: Instant = Instant.now()
)

@Repository
interface BookReviewRepository : JpaRepository<BookReview, UUID> {
    fun findByUserIdAndBookId(userId: UUID, bookId: UUID): BookReview?
    fun findByBookIdOrderByCreatedAtDesc(bookId: UUID, pageable: Pageable): Page<BookReview>
}

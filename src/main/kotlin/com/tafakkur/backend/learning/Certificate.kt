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
@Table(name = "certificates")
class Certificate(
    @Id var id: UUID = UUID.randomUUID(),

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id")
    var user: AppUser = AppUser(),

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "book_id")
    var book: Book = Book(),

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "attempt_id")
    var attempt: QuizAttempt? = null,

    @Column(name = "certificate_no", nullable = false, unique = true)
    var certificateNo: String = "",

    @Column(name = "full_name", nullable = false)
    var fullName: String = "",

    @Column(name = "book_title", nullable = false)
    var bookTitle: String = "",

    @Column(nullable = false)
    var score: Int = 100,

    @Column(name = "file_key", nullable = false)
    var fileKey: String = "",

    @Column(name = "created_at", nullable = false, updatable = false)
    var createdAt: Instant = Instant.now()
)

@Repository
interface CertificateRepository : JpaRepository<Certificate, UUID> {
    fun findByUserIdOrderByCreatedAtDesc(userId: UUID): List<Certificate>
    fun findByUserIdAndBookId(userId: UUID, bookId: UUID): Certificate?
}

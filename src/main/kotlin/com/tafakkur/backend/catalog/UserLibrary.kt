package com.tafakkur.backend.catalog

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

enum class AccessSource { FREE, COIN_PURCHASE, PREMIUM, ADMIN_GIFT }

@Entity
@Table(name = "user_book_access")
class UserBookAccess(
    @Id var id: UUID = UUID.randomUUID(),

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id")
    var user: AppUser = AppUser(),

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "book_id")
    var book: Book = Book(),

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    var source: AccessSource = AccessSource.FREE,

    @Column(name = "granted_at", nullable = false, updatable = false)
    var grantedAt: Instant = Instant.now()
)

@Entity
@Table(name = "user_library")
class LibraryItem(
    @Id var id: UUID = UUID.randomUUID(),

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id")
    var user: AppUser = AppUser(),

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "book_id")
    var book: Book = Book(),

    @Column(name = "is_favorite", nullable = false)
    var isFavorite: Boolean = false,

    @Column(name = "last_page", nullable = false)
    var lastPage: Int = 0,

    @Column(nullable = false)
    var percent: Int = 0,

    var bookmark: String? = null,

    @Column(name = "updated_at", nullable = false)
    var updatedAt: Instant = Instant.now()
)

@Repository
interface UserBookAccessRepository : JpaRepository<UserBookAccess, UUID> {
    fun existsByUserIdAndBookId(userId: UUID, bookId: UUID): Boolean
}

@Repository
interface LibraryRepository : JpaRepository<LibraryItem, UUID> {
    fun findByUserIdAndBookId(userId: UUID, bookId: UUID): LibraryItem?
    fun findByUserIdOrderByUpdatedAtDesc(userId: UUID): List<LibraryItem>
}

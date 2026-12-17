package com.tafakkur.backend.catalog

import com.tafakkur.backend.common.ApiException
import com.tafakkur.backend.config.FileAccessService
import com.tafakkur.backend.security.CurrentUser
import com.tafakkur.backend.user.AppUser
import com.tafakkur.backend.user.UserRepository
import com.tafakkur.backend.wallet.CoinService
import com.tafakkur.backend.wallet.CoinTxType
import com.tafakkur.backend.wallet.UserPremiumRepository
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Instant
import java.util.UUID

data class BookViewDto(
    val id: UUID,
    val title: String,
    val author: String,
    val description: String?,
    val category: String?,
    val bookType: String,
    val filmUrl: String?,
    val isPaid: Boolean,
    val priceCoins: Long,
    val premiumOnly: Boolean,
    val ratingAvg: Double,
    val ratingCount: Int,
    val hasPdf: Boolean,
    val hasAudio: Boolean,
    val hasFilm: Boolean,
    val hasCartoon: Boolean
)

@Service
class BookService(
    private val books: BookRepository,
    private val access: UserBookAccessRepository,
    private val views: BookViewRepository,
    private val library: LibraryRepository,
    private val users: UserRepository,
    private val coins: CoinService,
    private val premiums: UserPremiumRepository,
    private val files: FileAccessService
) {
    @Transactional(readOnly = true)
    fun list(q: String?, categoryId: UUID?, paid: Boolean?, pageable: Pageable): Page<BookViewDto> =
        books.search(q?.trim()?.ifBlank { null }, categoryId, paid, pageable).map { it.toDto() }

    @Transactional(readOnly = true)
    fun popular(limit: Int): List<BookViewDto> = books.findPopular(limit.coerceIn(1, 50)).map { it.toDto() }

    @Transactional(readOnly = true)
    fun byAuthor(author: String, pageable: Pageable): Page<BookViewDto> =
        books.findByAuthor(author.trim(), pageable).map { it.toDto() }

    @Transactional(readOnly = true)
    fun byType(type: BookType, pageable: Pageable): Page<BookViewDto> =
        books.findByBookType(type, pageable).map { it.toDto() }

    @Transactional(readOnly = true)
    fun get(bookId: UUID): BookViewDto =
        books.findById(bookId).orElseThrow { ApiException.notFound("BOOK_NOT_FOUND") }.toDto()

    @Transactional
    fun recordView(bookId: UUID) {
        val book = books.findById(bookId).orElseThrow { ApiException.notFound("BOOK_NOT_FOUND") }
        views.save(BookView(book = book, user = users.findById(CurrentUser.id()).orElse(null)))
    }

    @Transactional(readOnly = true)
    fun assertCanRead(userId: UUID, book: Book) {
        if (!book.isPaid && !book.premiumOnly) return
        if (access.existsByUserIdAndBookId(userId, book.id)) return
        if (hasPremium(userId)) return
        throw ApiException.forbidden(
            if (book.premiumOnly) "Premium talab qilinadi" else "Bu kitob sotib olinmagan"
        )
    }

    @Transactional(readOnly = true)
    fun accessInfo(userId: UUID, bookId: UUID): Map<String, Any?> {
        val book = books.findById(bookId).orElseThrow { ApiException.notFound("BOOK_NOT_FOUND") }
        val allowed = runCatching { assertCanRead(userId, book) }.isSuccess
        val view = book.toDto()
        return mapOf(
            "allowed" to allowed,
            "hasPdf" to view.hasPdf,
            "hasAudio" to view.hasAudio,
            "hasFilm" to view.hasFilm,
            "hasCartoon" to view.hasCartoon,
            "filmUrl" to view.filmUrl
        )
    }

    /** O'qish huquqi tekshirilgandan keyin vaqtli havolalar qaytaradi. */
    @Transactional
    fun mediaUrls(userId: UUID, bookId: UUID): Map<String, Any?> {
        val book = books.findById(bookId).orElseThrow { ApiException.notFound("BOOK_NOT_FOUND") }
        assertCanRead(userId, book)
        views.save(BookView(book = book, user = users.findById(userId).orElse(null)))
        return mapOf(
            "pdf" to book.pdfKey?.let { files.sign(it) },
            "audio" to book.audioKey?.let { files.sign(it) },
            "film" to book.filmKey?.let { files.sign(it) },
            "filmUrl" to book.filmUrl,
            "cartoon" to book.cartoonKey?.let { files.sign(it) },
            "ttsReady" to (book.ttsStatus == TtsStatus.READY)
        )
    }

    @Transactional
    fun toggleFavorite(bookId: UUID) {
        val user = users.findById(CurrentUser.id()).orElseThrow { ApiException.notFound() }
        val book = books.findById(bookId).orElseThrow { ApiException.notFound("BOOK_NOT_FOUND") }
        val item = library.findByUserIdAndBookId(user.id, bookId) ?: LibraryItem(user = user, book = book)
        item.isFavorite = !item.isFavorite
        item.updatedAt = Instant.now()
        library.save(item)
    }

    @Transactional
    fun purchase(userId: UUID, bookId: UUID) {
        val book = books.findById(bookId).orElseThrow { ApiException.notFound("BOOK_NOT_FOUND") }
        if (access.existsByUserIdAndBookId(userId, bookId)) return

        val source = when {
            hasPremium(userId) -> AccessSource.PREMIUM
            !book.isPaid && !book.premiumOnly -> AccessSource.FREE
            else -> {
                coins.apply(
                    userId = userId,
                    amount = -book.priceCoins,
                    type = CoinTxType.BOOK_PURCHASE,
                    referenceId = bookId.toString(),
                    description = "Kitob: ${book.title}"
                )
                AccessSource.COIN_PURCHASE
            }
        }
        val user = users.findById(userId).orElseThrow { ApiException.notFound() }
        access.save(UserBookAccess(user = user, book = book, source = source))
    }

    @Transactional
    fun updateProgress(bookId: UUID, page: Int, percent: Int, bookmark: String?) {
        val user = users.findById(CurrentUser.id()).orElseThrow { ApiException.notFound() }
        val book = books.findById(bookId).orElseThrow { ApiException.notFound("BOOK_NOT_FOUND") }
        val item = library.findByUserIdAndBookId(user.id, bookId) ?: LibraryItem(user = user, book = book)
        item.lastPage = page.coerceAtLeast(0)
        item.percent = percent.coerceIn(0, 100)
        item.bookmark = bookmark
        item.updatedAt = Instant.now()
        library.save(item)
    }

    @Transactional(readOnly = true)
    fun myLibrary(): List<BookViewDto> =
        library.findByUserIdOrderByUpdatedAtDesc(CurrentUser.id()).map { it.book.toDto() }

    private fun hasPremium(userId: UUID): Boolean {
        val p = premiums.findTopByUserIdOrderByExpiresAtDesc(userId) ?: return false
        return p.expiresAt > Instant.now()
    }

    private fun Book.toDto() = BookViewDto(
        id = id,
        title = title,
        author = author,
        description = description,
        category = category?.name,
        bookType = bookType.name,
        filmUrl = filmUrl,
        isPaid = isPaid,
        priceCoins = priceCoins,
        premiumOnly = premiumOnly,
        ratingAvg = ratingAvg,
        ratingCount = ratingCount,
        hasPdf = pdfKey != null,
        hasAudio = audioKey != null || ttsStatus == TtsStatus.READY,
        hasFilm = filmKey != null || filmUrl != null,
        hasCartoon = cartoonKey != null
    )
}

package com.tafakkur.backend.learning

import com.tafakkur.backend.catalog.Book
import com.tafakkur.backend.catalog.BookRepository
import com.tafakkur.backend.catalog.BookService
import com.tafakkur.backend.common.ApiException
import com.tafakkur.backend.config.FileAccessService
import com.tafakkur.backend.config.StorageService
import com.tafakkur.backend.security.CurrentUser
import com.tafakkur.backend.user.AppUser
import com.tafakkur.backend.user.UserRepository
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.UUID

@Service
class LearningService(
    private val books: BookRepository,
    private val users: UserRepository,
    private val bookService: BookService,
    private val bookmarks: BookmarkRepository,
    private val reviews: BookReviewRepository,
    private val completions: BookCompletionRepository,
    private val quizzes: BookQuizRepository,
    private val questions: QuizQuestionRepository,
    private val attempts: QuizAttemptRepository,
    private val certificates: CertificateRepository,
    private val files: FileAccessService,
    private val storage: StorageService,
    private val pdf: CertificatePdfService
) {
    // ---------- Xatcho'p ----------
    @Transactional(readOnly = true)
    fun bookmarks(bookId: UUID): List<BookmarkView> {
        ensureBook(bookId)
        return bookmarks.findByUserIdAndBookId(CurrentUser.id(), bookId).map { it.view() }
    }

    @Transactional
    fun saveBookmark(bookId: UUID, req: BookmarkRequest): BookmarkView {
        val userId = CurrentUser.id()
        val book = ensureBook(bookId)
        val kind = runCatching { BookmarkKind.valueOf(req.kind.trim().uppercase()) }
            .getOrElse { throw ApiException.badRequest("INVALID_BOOKMARK_KIND", "kind faqat TEXT yoki AUDIO bo'lishi kerak") }
        val item = bookmarks.findByUserIdAndBookIdAndKind(userId, bookId, kind)
            ?: Bookmark(user = users.findById(userId).orElseThrow { ApiException.notFound() }, book = book, kind = kind)
        item.position = req.position.coerceAtLeast(0)
        item.page = req.page?.coerceAtLeast(0)
        item.note = req.note?.takeIf { it.isNotBlank() }?.trim()
        item.updatedAt = Instant.now()
        return bookmarks.save(item).view()
    }

    @Transactional
    fun deleteBookmark(bookId: UUID, kind: String) {
        val parsed = runCatching { BookmarkKind.valueOf(kind.trim().uppercase()) }
            .getOrElse { throw ApiException.badRequest("INVALID_BOOKMARK_KIND", "kind faqat TEXT yoki AUDIO bo'lishi kerak") }
        val item = bookmarks.findByUserIdAndBookIdAndKind(CurrentUser.id(), bookId, parsed)
            ?: throw ApiException.notFound("BOOKMARK_NOT_FOUND")
        bookmarks.delete(item)
    }

    // ---------- Fikr va baho ----------
    @Transactional
    fun saveReview(bookId: UUID, req: ReviewRequest): ReviewView {
        val userId = CurrentUser.id()
        val book = ensureBook(bookId)
        bookService.assertCanRead(userId, book)
        val user = users.findById(userId).orElseThrow { ApiException.notFound() }
        val review = reviews.findByUserIdAndBookId(userId, bookId)
            ?: BookReview(user = user, book = book)
        review.rating = req.rating
        review.comment = req.comment?.takeIf { it.isNotBlank() }?.trim()
        review.updatedAt = Instant.now()
        return reviews.save(review).view()
    }

    @Transactional(readOnly = true)
    fun reviews(bookId: UUID, pageable: Pageable): Page<ReviewView> {
        ensureBook(bookId)
        return reviews.findByBookIdOrderByCreatedAtDesc(bookId, pageable).map { it.view() }
    }

    @Transactional
    fun deleteReview(bookId: UUID) {
        val review = reviews.findByUserIdAndBookId(CurrentUser.id(), bookId)
            ?: throw ApiException.notFound("REVIEW_NOT_FOUND")
        reviews.delete(review)
    }

    // ---------- Tugatish va test ----------
    @Transactional
    fun complete(bookId: UUID): Map<String, Any> {
        val userId = CurrentUser.id()
        val book = ensureBook(bookId)
        bookService.assertCanRead(userId, book)
        if (completions.findByUserIdAndBookId(userId, bookId) == null) {
            completions.save(
                BookCompletion(
                    user = users.findById(userId).orElseThrow { ApiException.notFound() },
                    book = book
                )
            )
        }
        return mapOf("bookId" to bookId.toString(), "completed" to true, "quizAvailable" to (quizzes.findByBookId(bookId)?.isActive == true))
    }

    @Transactional(readOnly = true)
    fun quiz(bookId: UUID): QuizView {
        val userId = CurrentUser.id()
        ensureBook(bookId)
        requireCompleted(userId, bookId)
        val quiz = quizzes.findByBookId(bookId) ?: throw ApiException.notFound("QUIZ_NOT_FOUND")
        if (!quiz.isActive) throw ApiException.badRequest("QUIZ_INACTIVE", "Test hozircha faol emas")
        return QuizView(
            id = quiz.id,
            bookId = bookId,
            title = quiz.title,
            passingScore = quiz.passingScore,
            completed = true,
            questions = questions.findByQuizIdOrderByPositionAsc(quiz.id).map { question ->
                QuizQuestionView(question.id, question.prompt, question.options.toList(), question.position)
            }
        )
    }

    @Transactional
    fun attempt(bookId: UUID, req: QuizAttemptRequest): QuizAttemptView {
        val userId = CurrentUser.id()
        ensureBook(bookId)
        requireCompleted(userId, bookId)
        val quiz = quizzes.findByBookId(bookId) ?: throw ApiException.notFound("QUIZ_NOT_FOUND")
        if (!quiz.isActive) throw ApiException.badRequest("QUIZ_INACTIVE", "Test hozircha faol emas")

        val questionList = questions.findByQuizIdOrderByPositionAsc(quiz.id)
        if (questionList.isEmpty()) throw ApiException.badRequest("QUIZ_EMPTY", "Test savollari kiritilmagan")
        if (req.answers.size != questionList.size) {
            throw ApiException.badRequest("ANSWERS_COUNT_INVALID", "Barcha savollarga javob berish kerak")
        }

        var correct = 0
        questionList.forEachIndexed { index, question ->
            val answer = req.answers[index]
            if (answer !in question.options.indices) {
                throw ApiException.badRequest("ANSWER_INDEX_INVALID", "$answer javob varianti mavjud emas")
            }
            if (answer == question.correctIndex) correct++
        }
        val score = correct * 100 / questionList.size
        val passed = score >= quiz.passingScore
        val attempt = attempts.save(
            QuizAttempt(
                quiz = quiz,
                user = users.findById(userId).orElseThrow { ApiException.notFound() },
                answers = req.answers.toMutableList(),
                score = score,
                correctCount = correct,
                totalQuestions = questionList.size,
                passed = passed
            )
        )

        val certificate = if (passed) issueCertificate(userId, bookId, attempt.id, score) else null
        return QuizAttemptView(score, correct, questionList.size, passed, certificate)
    }

    // ---------- Sertifikatlar ----------
    @Transactional(readOnly = true)
    fun certificates(): List<CertificateView> =
        certificates.findByUserIdOrderByCreatedAtDesc(CurrentUser.id()).map { it.view() }

    @Transactional(readOnly = true)
    fun certificate(certificateId: UUID): CertificateView {
        val cert = certificates.findById(certificateId).orElseThrow { ApiException.notFound("CERTIFICATE_NOT_FOUND") }
        if (cert.user.id != CurrentUser.id()) throw ApiException.forbidden()
        return cert.view()
    }

    private fun issueCertificate(userId: UUID, bookId: UUID, attemptId: UUID, score: Int): CertificateView {
        certificates.findByUserIdAndBookId(userId, bookId)?.let { return it.view() }
        val user = users.findById(userId).orElseThrow { ApiException.notFound() }
        val book = books.findById(bookId).orElseThrow { ApiException.notFound("BOOK_NOT_FOUND") }
        val no = "TAF-${java.time.Year.now().value}-${UUID.randomUUID().toString().filter { it.isLetterOrDigit() }.take(8).uppercase()}"
        val fileKey = "certificates/$no.pdf"
        val issuedAt = DateTimeFormatter.ofPattern("dd.MM.yyyy")
            .withZone(ZoneOffset.UTC)
            .format(Instant.now())
        storage.storeBytes(
            fileKey,
            pdf.generate(
                CertificatePdfData(
                    certificateNo = no,
                    fullName = user.fullName,
                    bookTitle = book.title,
                    score = score,
                    issuedAt = issuedAt
                )
            )
        )
        val cert = certificates.save(
            Certificate(
                user = user,
                book = book,
                attempt = attempts.findById(attemptId).orElse(null),
                certificateNo = no,
                fullName = user.fullName,
                bookTitle = book.title,
                score = score,
                fileKey = fileKey
            )
        )
        return cert.view()
    }

    private fun ensureBook(bookId: UUID): Book =
        books.findById(bookId).orElseThrow { ApiException.notFound("BOOK_NOT_FOUND") }

    private fun requireCompleted(userId: UUID, bookId: UUID) {
        if (!completions.existsByUserIdAndBookId(userId, bookId)) {
            throw ApiException.forbidden("Kitobni tugatganligingizni tasdiqlang")
        }
    }

    private fun Bookmark.view() = BookmarkView(
        id = id,
        kind = kind.name,
        position = position,
        page = page,
        note = note,
        updatedAt = updatedAt.toString()
    )

    private fun BookReview.view() = ReviewView(
        id = id,
        publicId = user.publicId,
        fullName = user.fullName,
        rating = rating,
        comment = comment,
        createdAt = createdAt.toString()
    )

    private fun Certificate.view() = CertificateView(
        id = id,
        certificateNo = certificateNo,
        bookId = book.id,
        bookTitle = bookTitle,
        fullName = fullName,
        score = score,
        downloadUrl = files.sign(fileKey),
        createdAt = createdAt.toString()
    )
}

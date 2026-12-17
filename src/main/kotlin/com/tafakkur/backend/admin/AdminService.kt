package com.tafakkur.backend.admin

import com.tafakkur.backend.catalog.Book
import com.tafakkur.backend.catalog.BookRepository
import com.tafakkur.backend.catalog.BookType
import com.tafakkur.backend.catalog.Category
import com.tafakkur.backend.catalog.CategoryRepository
import com.tafakkur.backend.catalog.Tag
import com.tafakkur.backend.catalog.TagRepository
import com.tafakkur.backend.catalog.TtsStatus
import com.tafakkur.backend.common.ApiException
import com.tafakkur.backend.config.StorageService
import com.tafakkur.backend.learning.BookQuiz
import com.tafakkur.backend.learning.BookQuizRepository
import com.tafakkur.backend.learning.BookReviewRepository
import com.tafakkur.backend.learning.QuizQuestion
import com.tafakkur.backend.learning.QuizQuestionRepository
import com.tafakkur.backend.notification.NotificationService
import com.tafakkur.backend.payment.PaymentRepository
import com.tafakkur.backend.security.CurrentUser
import com.tafakkur.backend.user.AppUser
import com.tafakkur.backend.user.IdSequenceService
import com.tafakkur.backend.user.Role
import com.tafakkur.backend.user.UserRepository
import com.tafakkur.backend.wallet.CoinService
import com.tafakkur.backend.wallet.CoinTxType
import com.tafakkur.backend.wallet.PremiumPlan
import com.tafakkur.backend.wallet.PremiumPlanRepository
import com.tafakkur.backend.wallet.UserPremium
import com.tafakkur.backend.wallet.UserPremiumRepository
import jakarta.persistence.EntityManager
import org.springframework.data.domain.PageRequest
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.multipart.MultipartFile
import java.time.Instant
import java.util.UUID

@Service
class AdminService(
    private val em: EntityManager,
    private val users: UserRepository,
    private val ids: IdSequenceService,
    private val encoder: PasswordEncoder,
    private val books: BookRepository,
    private val categories: CategoryRepository,
    private val tags: TagRepository,
    private val coinService: CoinService,
    private val userPremium: UserPremiumRepository,
    private val premiumPlans: PremiumPlanRepository,
    private val prizes: PrizeRepository,
    private val payments: PaymentRepository,
    private val audit: AuditLogRepository,
    private val quizzes: BookQuizRepository,
    private val quizQuestions: QuizQuestionRepository,
    private val reviews: BookReviewRepository,
    private val notifications: NotificationService,
    private val storage: StorageService
) {
    private fun log(action: String, entity: String, entityId: String? = null, details: Map<String, Any> = emptyMap()) {
        audit.save(
            AuditLog(
                adminId = CurrentUser.id(),
                action = action,
                entity = entity,
                entityId = entityId,
                details = details.toMutableMap()
            )
        )
    }

    private fun requireAdmin(): AppUser {
        val me = users.findById(CurrentUser.id()).orElseThrow { ApiException.unauthorized() }
        if (me.role !in setOf(Role.ADMIN, Role.SUPER_ADMIN)) throw ApiException.forbidden()
        return me
    }

    // ---------- Statistika ----------
    @Transactional(readOnly = true)
    fun stats(): Map<String, Any> {
        fun count(sql: String) = (em.createNativeQuery(sql).singleResult as Number).toLong()
        return mapOf(
            "users" to count("select count(*) from users where role = 'USER'"),
            "admins" to count("select count(*) from users where role in ('ADMIN','SUPER_ADMIN')"),
            "books" to count("select count(*) from books"),
            "paidBooks" to count("select count(*) from books where is_paid"),
            "premiumBooks" to count("select count(*) from books where premium_only"),
            "successfulPayments" to count("select count(*) from payments where status = 'SUCCESS'"),
            "moneyTotal" to count("select coalesce(sum(amount_money),0) from payments where status = 'SUCCESS'"),
            "referrals" to count("select count(*) from referral_rewards"),
            "coinsInCirculation" to count("select coalesce(sum(coins),0) from users"),
            "views7d" to count("select count(*) from book_views where viewed_at > now() - interval '7 days'"),
            "reviews" to count("select count(*) from book_reviews"),
            "bookmarks" to count("select count(*) from bookmarks"),
            "completions" to count("select count(*) from book_completions"),
            "quizzes" to count("select count(*) from book_quizzes"),
            "certificates" to count("select count(*) from certificates"),
            "notifications" to count("select count(*) from notifications"),
            "unreadNotifications" to count("select count(*) from notifications where is_read = false")
        )
    }

    // ---------- Kitoblar ----------
    private fun parseBookType(value: String?): BookType =
        if (value.isNullOrBlank()) BookType.ADABIY
        else runCatching { BookType.valueOf(value.trim().uppercase()) }
            .getOrElse { throw ApiException.badRequest("INVALID_BOOK_TYPE", "bookType: DARSLIK, ADABIY yoki QOSHIMCHA bo'lishi kerak") }

    @Transactional
    fun createBook(req: BookRequest): Map<String, Any> {
        requireAdmin()
        val book = Book(
            title = req.title.trim(),
            author = req.author.trim(),
            description = req.description?.trim(),
            bookType = parseBookType(req.bookType),
            filmUrl = req.filmUrl?.trim()?.ifBlank { null },
            coverKey = req.coverKey,
            pdfKey = req.pdfKey,
            audioKey = req.audioKey,
            filmKey = req.filmKey,
            cartoonKey = req.cartoonKey,
            isPaid = req.isPaid,
            priceCoins = if (req.isPaid) req.priceCoins.coerceAtLeast(0) else 0,
            premiumOnly = req.premiumOnly,
            isPublished = req.isPublished
        )
        req.category?.takeIf { it.isNotBlank() }?.let { name ->
            book.category = categories.findByNameIgnoreCase(name.trim()) ?: categories.save(Category(name = name.trim()))
        }
        req.tags.map { it.trim() }.filter { it.isNotBlank() }.distinct().forEach { name ->
            book.tags.add(tags.findByNameIgnoreCase(name) ?: tags.save(Tag(name = name)))
        }
        books.save(book)
        val notified = notifications.notifyNewBook(book)
        log("BOOK_CREATE", "book", book.id.toString(), mapOf("title" to book.title, "notifications" to notified))
        return mapOf("id" to book.id.toString(), "title" to book.title, "notifications" to notified)
    }

    @Transactional
    fun bulkImport(req: BulkImportRequest): Map<String, Any> {
        val me = requireAdmin()
        if (me.role != Role.SUPER_ADMIN) throw ApiException.forbidden("Faqat super admin import qila oladi")
        var saved = 0
        req.books.take(500).forEach { createBook(it); saved++ }
        log("BOOK_IMPORT", "book", null, mapOf("count" to saved))
        return mapOf("imported" to saved, "limit" to 500)
    }

    @Transactional
    fun updateBook(id: UUID, req: BookRequest): Map<String, Any> {
        requireAdmin()
        val book = books.findById(id).orElseThrow { ApiException.notFound("BOOK_NOT_FOUND") }
        book.title = req.title.trim(); book.author = req.author.trim()
        req.description?.let { book.description = it.trim() }
        book.bookType = parseBookType(req.bookType)
        req.filmUrl?.let { book.filmUrl = it.trim().ifBlank { null } }
        book.isPaid = req.isPaid
        book.priceCoins = if (req.isPaid) req.priceCoins.coerceAtLeast(0) else 0
        book.premiumOnly = req.premiumOnly
        book.isPublished = req.isPublished
        req.category?.takeIf { it.isNotBlank() }?.let { name ->
            book.category = categories.findByNameIgnoreCase(name.trim()) ?: categories.save(Category(name = name.trim()))
        }
        books.save(book)
        log("BOOK_UPDATE", "book", id.toString(), mapOf("title" to book.title))
        return mapOf("id" to id.toString(), "title" to book.title)
    }

    @Transactional
    fun deleteBook(id: UUID): Map<String, String> {
        requireAdmin()
        val book = books.findById(id).orElseThrow { ApiException.notFound("BOOK_NOT_FOUND") }
        book.isPublished = false
        log("BOOK_ARCHIVE", "book", id.toString())
        return mapOf("status" to "archived")
    }

    @Transactional
    fun updateMedia(id: UUID, req: MediaRequest): Map<String, Any> {
        requireAdmin()
        val book = books.findById(id).orElseThrow { ApiException.notFound("BOOK_NOT_FOUND") }
        req.coverKey?.let { book.coverKey = it }
        req.pdfKey?.let { book.pdfKey = it }
        req.audioKey?.let { book.audioKey = it }
        req.filmKey?.let { book.filmKey = it }
        req.cartoonKey?.let { book.cartoonKey = it }
        req.ttsStatus?.let { runCatching { book.ttsStatus = TtsStatus.valueOf(it.uppercase()) } }
        req.filmUrl?.let { book.filmUrl = it.trim().ifBlank { null } }
        books.save(book)
        log("BOOK_MEDIA", "book", id.toString())
        return mapOf("id" to id.toString(), "status" to "ok")
    }

    /** PDF, audio, muqova, kino yoki multfilm faylini yuklaydi. */
    @Transactional
    fun uploadMedia(id: UUID, kind: String, file: MultipartFile): Map<String, Any> {
        requireAdmin()
        val book = books.findById(id).orElseThrow { ApiException.notFound("BOOK_NOT_FOUND") }
        if (file.isEmpty) throw ApiException.badRequest("EMPTY_FILE", "Fayl bo'sh")
        if (file.size > 200L * 1024 * 1024) throw ApiException.badRequest("FILE_TOO_LARGE", "Fayl 200 MB dan katta")
        val key = storage.store(file, kind.lowercase())
        when (kind.trim().lowercase()) {
            "cover" -> book.coverKey = key
            "pdf" -> book.pdfKey = key
            "audio" -> book.audioKey = key
            "film" -> book.filmKey = key
            "cartoon" -> book.cartoonKey = key
            else -> throw ApiException.badRequest(
                "INVALID_MEDIA_KIND", "kind: cover, pdf, audio, film yoki cartoon bo'lishi kerak"
            )
        }
        books.save(book)
        log("BOOK_UPLOAD", "book", id.toString(), mapOf("kind" to kind, "key" to key, "size" to file.size))
        return mapOf("id" to id.toString(), "kind" to kind.lowercase(), "key" to key, "size" to file.size)
    }

    // ---------- Kitob testi ----------
    @Transactional
    fun saveQuiz(bookId: UUID, req: QuizRequest): Map<String, Any> {
        requireAdmin()
        val book = books.findById(bookId).orElseThrow { ApiException.notFound("BOOK_NOT_FOUND") }
        if (req.questions.isEmpty() || req.questions.size > 20) {
            throw ApiException.badRequest("QUIZ_QUESTIONS_INVALID", "Testda 1 dan 20 gacha savol bo'lishi kerak")
        }
        req.questions.forEach { q ->
            if (q.prompt.isBlank()) throw ApiException.badRequest("QUIZ_QUESTION_EMPTY", "Savol matni bo'sh bo'lmaydi")
            if (q.options.size !in 2..6) throw ApiException.badRequest("QUIZ_OPTIONS_INVALID", "Har savolda 2-6 variant bo'lishi kerak")
            if (q.correctIndex !in q.options.indices) {
                throw ApiException.badRequest("QUIZ_CORRECT_INDEX_INVALID", "To'g'ri javob indeksi noto'g'ri")
            }
        }
        val quiz = quizzes.findByBookId(bookId) ?: BookQuiz(book = book)
        quiz.title = req.title?.takeIf { it.isNotBlank() }?.trim() ?: "Kitob testi"
        quiz.passingScore = req.passingScore.coerceIn(1, 100)
        quiz.isActive = req.isActive
        quiz.updatedAt = Instant.now()
        val saved = quizzes.save(quiz)
        quizQuestions.deleteByQuizId(saved.id)
        req.questions.forEachIndexed { index, q ->
            quizQuestions.save(
                QuizQuestion(
                    quiz = saved,
                    prompt = q.prompt.trim(),
                    options = q.options.map { it.trim() }.toMutableList(),
                    correctIndex = q.correctIndex,
                    explanation = q.explanation?.takeIf { it.isNotBlank() }?.trim(),
                    position = index
                )
            )
        }
        log("QUIZ_SAVE", "book", bookId.toString(), mapOf("questions" to req.questions.size))
        return mapOf("id" to saved.id.toString(), "bookId" to bookId.toString(), "questions" to req.questions.size)
    }

    @Transactional(readOnly = true)
    fun quiz(bookId: UUID): Map<String, Any> {
        requireAdmin()
        val quiz = quizzes.findByBookId(bookId) ?: throw ApiException.notFound("QUIZ_NOT_FOUND")
        return mapOf(
            "id" to quiz.id.toString(),
            "bookId" to bookId.toString(),
            "title" to quiz.title,
            "passingScore" to quiz.passingScore,
            "isActive" to quiz.isActive,
            "questions" to quizQuestions.findByQuizIdOrderByPositionAsc(quiz.id).map { q ->
                mapOf(
                    "id" to q.id.toString(),
                    "prompt" to q.prompt,
                    "options" to q.options,
                    "correctIndex" to q.correctIndex,
                    "explanation" to q.explanation,
                    "position" to q.position
                )
            }
        )
    }

    @Transactional
    fun deleteQuiz(bookId: UUID): Map<String, String> {
        requireAdmin()
        val quiz = quizzes.findByBookId(bookId) ?: throw ApiException.notFound("QUIZ_NOT_FOUND")
        quizQuestions.deleteByQuizId(quiz.id)
        quizzes.delete(quiz)
        log("QUIZ_DELETE", "book", bookId.toString())
        return mapOf("status" to "deleted")
    }

    // ---------- Foydalanuvchilar ----------
    @Transactional(readOnly = true)
    fun listUsers(q: String?, blocked: Boolean?, page: Int, size: Int): List<Map<String, Any?>> {
        requireAdmin()
        val p = PageRequest.of(page.coerceAtLeast(0), size.coerceIn(1, 100))
        val sql = StringBuilder("select public_id, full_name, phone, coins, is_blocked, role from users where role = 'USER'")
        if (!q.isNullOrBlank()) sql.append(" and (full_name ilike :q or phone ilike :q)")
        if (blocked != null) sql.append(" and is_blocked = :blocked")
        sql.append(" order by public_id offset :off limit :lim")
        val query = em.createNativeQuery(sql.toString())
        if (!q.isNullOrBlank()) query.setParameter("q", "%$q%")
        if (blocked != null) query.setParameter("blocked", blocked)
        query.setParameter("off", p.offset); query.setParameter("lim", p.pageSize)
        @Suppress("UNCHECKED_CAST")
        return (query.resultList as List<Array<Any?>>).map { row ->
            mapOf(
                "publicId" to (row[0] as Number).toInt(),
                "fullName" to row[1],
                "phone" to row[2],
                "coins" to (row[3] as Number).toLong(),
                "blocked" to row[4],
                "role" to row[5]
            )
        }
    }

    @Transactional
    fun blockUser(publicId: Int, req: BlockRequest): Map<String, Any> {
        requireAdmin()
        val user = users.findByPublicId(publicId) ?: throw ApiException.notFound("USER_NOT_FOUND")
        if (user.role != Role.USER) throw ApiException.badRequest("CANNOT_BLOCK_ADMIN", "Admin bloklanmaydi")
        user.isBlocked = req.blocked
        log(if (req.blocked) "USER_BLOCK" else "USER_UNBLOCK", "user", publicId.toString())
        return mapOf("publicId" to publicId, "blocked" to req.blocked)
    }

    @Transactional
    fun giftCoins(publicId: Int, req: CoinsGiftRequest): Map<String, Any> {
        requireAdmin()
        val user = users.findByPublicId(publicId) ?: throw ApiException.notFound("USER_NOT_FOUND")
        if (req.amount == 0L) throw ApiException.badRequest("INVALID_AMOUNT", "Summa 0 bo'lishi mumkin emas")
        val balance = coinService.apply(
            user.id, req.amount, CoinTxType.ADMIN_GIFT,
            description = req.reason ?: "Admin sovg'asi"
        )
        log("COIN_GIFT", "user", publicId.toString(), mapOf("amount" to req.amount))
        return mapOf("publicId" to publicId, "balance" to balance)
    }

    @Transactional
    fun giftPremium(publicId: Int, req: PremiumGiftRequest): Map<String, Any> {
        requireAdmin()
        if (req.days <= 0) throw ApiException.badRequest("INVALID_DAYS", "Kunlar soni musbat bo'lishi kerak")
        val user = users.findByPublicId(publicId) ?: throw ApiException.notFound("USER_NOT_FOUND")
        val now = Instant.now()
        val current = userPremium.findTopByUserIdOrderByExpiresAtDesc(user.id)
        val start = if (current != null && current.expiresAt > now) current.expiresAt else now
        val expires = start.plusSeconds(req.days * 86_400L)
        val plan = premiumPlans.findByCode("GIFT")
        userPremium.save(UserPremium(user = user, plan = plan, startsAt = start, expiresAt = expires, source = "ADMIN_GIFT"))
        log("PREMIUM_GIFT", "user", publicId.toString(), mapOf("days" to req.days))
        return mapOf("publicId" to publicId, "expiresAt" to expires.toString())
    }

    // ---------- Admin yaratish ----------
    @Transactional
    fun createAdmin(req: CreateAdminRequest): Map<String, Any> {
        val me = requireAdmin()
        if (me.role != Role.SUPER_ADMIN) throw ApiException.forbidden("Faqat super admin admin yaratadi")
        if (users.existsByPhone(req.phone.trim())) {
            throw ApiException.conflict("PHONE_ALREADY_EXISTS", "Bu telefon band")
        }
        val admin = AppUser(
            publicId = ids.nextAdminPublicId(),
            phone = req.phone.trim(),
            passwordHash = encoder.encode(req.password),
            fullName = req.fullName.trim(),
            role = Role.ADMIN,
            referralCode = "ADM${UUID.randomUUID().toString().filter { it.isLetterOrDigit() }.take(6).uppercase()}"
        )
        users.save(admin)
        log("ADMIN_CREATE", "user", admin.publicId.toString())
        return mapOf("publicId" to admin.publicId, "role" to admin.role.name)
    }

    // ---------- Premium planlar ----------
    @Transactional
    fun savePlan(code: String, name: String, priceCoins: Long, durationDays: Int, isActive: Boolean): Map<String, Any> {
        requireAdmin()
        val plan = premiumPlans.findByCode(code) ?: PremiumPlan(code = code)
        plan.name = name; plan.priceCoins = priceCoins; plan.durationDays = durationDays; plan.isActive = isActive
        premiumPlans.save(plan)
        log("PLAN_SAVE", "premium_plan", code)
        return mapOf("code" to code, "priceCoins" to priceCoins)
    }

    // ---------- Sovrinlar ----------
    @Transactional(readOnly = true)
    fun listPrizes() = prizes.findByIsActiveTrueOrderByRequiredReferralsAsc()

    @Transactional
    fun savePrize(id: UUID?, req: PrizeRequest): Map<String, Any> {
        requireAdmin()
        val prize = id?.let { prizes.findById(it).orElseThrow { ApiException.notFound("PRIZE_NOT_FOUND") } } ?: Prize()
        prize.title = req.title.trim(); prize.description = req.description
        prize.requiredReferrals = req.requiredReferrals; prize.stock = req.stock
        prize.imageKey = req.imageKey; prize.isActive = req.isActive
        prizes.save(prize)
        log("PRIZE_SAVE", "prize", prize.id.toString())
        return mapOf("id" to prize.id.toString(), "title" to prize.title)
    }

    @Transactional
    fun deletePrize(id: UUID): Map<String, String> {
        requireAdmin()
        prizes.deleteById(id)
        log("PRIZE_DELETE", "prize", id.toString())
        return mapOf("status" to "deleted")
    }

    // ---------- To'lovlar va audit ----------
    @Transactional(readOnly = true)
    fun listPayments(page: Int, size: Int) =
        payments.findAll(PageRequest.of(page.coerceAtLeast(0), size.coerceIn(1, 100), org.springframework.data.domain.Sort.by("createdAt").descending())).content

    @Transactional(readOnly = true)
    fun auditLogs(page: Int, size: Int) =
        audit.findAllByOrderByCreatedAtDesc(PageRequest.of(page.coerceAtLeast(0), size.coerceIn(1, 100)))

    @Transactional(readOnly = true)
    fun listReviews(page: Int, size: Int): List<Map<String, Any?>> {
        requireAdmin()
        val p = PageRequest.of(page.coerceAtLeast(0), size.coerceIn(1, 100), org.springframework.data.domain.Sort.by("createdAt").descending())
        return reviews.findAll(p).content.map { r ->
            mapOf(
                "id" to r.id.toString(),
                "bookId" to r.book.id.toString(),
                "bookTitle" to r.book.title,
                "publicId" to r.user.publicId,
                "fullName" to r.user.fullName,
                "rating" to r.rating,
                "comment" to r.comment,
                "createdAt" to r.createdAt.toString()
            )
        }
    }

    @Transactional
    fun deleteReview(id: UUID): Map<String, String> {
        requireAdmin()
        val review = reviews.findById(id).orElseThrow { ApiException.notFound("REVIEW_NOT_FOUND") }
        reviews.delete(review)
        log("REVIEW_DELETE", "book_review", id.toString())
        return mapOf("status" to "deleted")
    }

    @Transactional(readOnly = true)
    fun admins(): List<Map<String, Any>> =
        users.findAll().filter { it.role != Role.USER }.map {
            mapOf("publicId" to it.publicId, "fullName" to it.fullName, "phone" to it.phone, "role" to it.role.name)
        }
}

package com.tafakkur.backend.learning

import com.tafakkur.backend.catalog.Book
import com.tafakkur.backend.user.AppUser
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.FetchType
import jakarta.persistence.Id
import jakarta.persistence.JoinColumn
import jakarta.persistence.ManyToOne
import jakarta.persistence.OneToOne
import jakarta.persistence.Table
import org.hibernate.annotations.JdbcTypeCode
import org.hibernate.type.SqlTypes
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.stereotype.Repository
import java.time.Instant
import java.util.UUID

@Entity
@Table(name = "book_quizzes")
class BookQuiz(
    @Id var id: UUID = UUID.randomUUID(),

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "book_id", unique = true)
    var book: Book = Book(),

    @Column(nullable = false)
    var title: String = "Kitob testi",

    @Column(name = "passing_score", nullable = false)
    var passingScore: Int = 100,

    @Column(name = "is_active", nullable = false)
    var isActive: Boolean = true,

    @Column(name = "created_at", nullable = false, updatable = false)
    var createdAt: Instant = Instant.now(),

    @Column(name = "updated_at", nullable = false)
    var updatedAt: Instant = Instant.now()
)

@Entity
@Table(name = "quiz_questions")
class QuizQuestion(
    @Id var id: UUID = UUID.randomUUID(),

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "quiz_id")
    var quiz: BookQuiz = BookQuiz(),

    @Column(nullable = false, columnDefinition = "text")
    var prompt: String = "",

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false, columnDefinition = "jsonb")
    var options: MutableList<String> = mutableListOf(),

    @Column(name = "correct_index", nullable = false)
    var correctIndex: Int = 0,

    @Column(columnDefinition = "text")
    var explanation: String? = null,

    @Column(name = "position_no", nullable = false)
    var position: Int = 0
)

@Entity
@Table(name = "quiz_attempts")
class QuizAttempt(
    @Id var id: UUID = UUID.randomUUID(),

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "quiz_id")
    var quiz: BookQuiz = BookQuiz(),

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id")
    var user: AppUser = AppUser(),

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false, columnDefinition = "jsonb")
    var answers: MutableList<Int> = mutableListOf(),

    @Column(nullable = false)
    var score: Int = 0,

    @Column(name = "correct_count", nullable = false)
    var correctCount: Int = 0,

    @Column(name = "total_questions", nullable = false)
    var totalQuestions: Int = 0,

    @Column(nullable = false)
    var passed: Boolean = false,

    @Column(name = "created_at", nullable = false, updatable = false)
    var createdAt: Instant = Instant.now()
)

@Repository
interface BookQuizRepository : JpaRepository<BookQuiz, UUID> {
    fun findByBookId(bookId: UUID): BookQuiz?
}

@Repository
interface QuizQuestionRepository : JpaRepository<QuizQuestion, UUID> {
    fun findByQuizIdOrderByPositionAsc(quizId: UUID): List<QuizQuestion>
    fun deleteByQuizId(quizId: UUID)
}

@Repository
interface QuizAttemptRepository : JpaRepository<QuizAttempt, UUID> {
    fun findByUserIdOrderByCreatedAtDesc(userId: UUID): List<QuizAttempt>
}

package com.tafakkur.backend.learning

import jakarta.validation.constraints.Max
import jakarta.validation.constraints.Min
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.NotEmpty
import jakarta.validation.constraints.Size
import java.util.UUID

data class BookmarkRequest(
    @field:NotBlank val kind: String,
    @field:Min(0) val position: Long = 0,
    val page: Int? = null,
    @field:Size(max = 2000) val note: String? = null
)

data class BookmarkView(
    val id: UUID,
    val kind: String,
    val position: Long,
    val page: Int?,
    val note: String?,
    val updatedAt: String
)

data class ReviewRequest(
    @field:Min(1) @field:Max(5) val rating: Int,
    @field:Size(max = 2000) val comment: String? = null
)

data class ReviewView(
    val id: UUID,
    val publicId: Int,
    val fullName: String,
    val rating: Int,
    val comment: String?,
    val createdAt: String
)

data class QuizQuestionView(
    val id: UUID,
    val prompt: String,
    val options: List<String>,
    val position: Int
)

data class QuizView(
    val id: UUID,
    val bookId: UUID,
    val title: String,
    val passingScore: Int,
    val completed: Boolean,
    val questions: List<QuizQuestionView>
)

data class QuizAttemptRequest(
    @field:NotEmpty val answers: List<Int>
)

data class CertificateView(
    val id: UUID,
    val certificateNo: String,
    val bookId: UUID,
    val bookTitle: String,
    val fullName: String,
    val score: Int,
    val downloadUrl: String,
    val createdAt: String
)

data class QuizAttemptView(
    val score: Int,
    val correctCount: Int,
    val totalQuestions: Int,
    val passed: Boolean,
    val certificate: CertificateView?
)

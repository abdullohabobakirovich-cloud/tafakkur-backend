package com.tafakkur.backend.learning

import jakarta.validation.Valid
import org.springframework.data.domain.PageRequest
import org.springframework.data.domain.Sort
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import java.util.UUID

@RestController
@RequestMapping("/api/v1")
class LearningController(private val service: LearningService) {
    // Xatcho'p: matn va audio uchun alohida saqlanadi
    @GetMapping("/books/{id}/bookmarks")
    fun bookmarks(@PathVariable id: UUID) = service.bookmarks(id)

    @PutMapping("/books/{id}/bookmarks")
    fun saveBookmark(@PathVariable id: UUID, @Valid @RequestBody req: BookmarkRequest) =
        service.saveBookmark(id, req)

    @DeleteMapping("/books/{id}/bookmarks/{kind}")
    fun deleteBookmark(@PathVariable id: UUID, @PathVariable kind: String): Map<String, String> {
        service.deleteBookmark(id, kind)
        return mapOf("status" to "deleted")
    }

    // Fikr va baho
    @PostMapping("/books/{id}/reviews")
    fun saveReview(@PathVariable id: UUID, @Valid @RequestBody req: ReviewRequest) = service.saveReview(id, req)

    @GetMapping("/books/{id}/reviews")
    fun reviews(
        @PathVariable id: UUID,
        @RequestParam(defaultValue = "0") page: Int,
        @RequestParam(defaultValue = "10") size: Int
    ) = service.reviews(
        id,
        PageRequest.of(page.coerceAtLeast(0), size.coerceIn(1, 50), Sort.by("createdAt").descending())
    )

    @DeleteMapping("/books/{id}/reviews")
    fun deleteReview(@PathVariable id: UUID): Map<String, String> {
        service.deleteReview(id)
        return mapOf("status" to "deleted")
    }

    // Kitobni tugatish va o'zini sinash
    @PostMapping("/books/{id}/complete")
    fun complete(@PathVariable id: UUID) = service.complete(id)

    @GetMapping("/books/{id}/quiz")
    fun quiz(@PathVariable id: UUID) = service.quiz(id)

    @PostMapping("/books/{id}/quiz/attempt")
    fun attempt(@PathVariable id: UUID, @Valid @RequestBody req: QuizAttemptRequest) = service.attempt(id, req)

    // Sertifikatlar
    @GetMapping("/me/certificates")
    fun certificates() = service.certificates()

    @GetMapping("/certificates/{id}")
    fun certificate(@PathVariable id: UUID) = service.certificate(id)
}

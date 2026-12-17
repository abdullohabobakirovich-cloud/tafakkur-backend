package com.tafakkur.backend.catalog

import com.tafakkur.backend.common.ApiException
import com.tafakkur.backend.security.CurrentUser
import org.springframework.data.domain.PageRequest
import org.springframework.data.domain.Sort
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PatchMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import java.util.UUID

data class ProgressRequest(val page: Int = 0, val percent: Int = 0, val bookmark: String? = null)

@RestController
@RequestMapping("/api/v1/books")
class BookController(private val service: BookService) {
    @GetMapping
    fun list(
        @RequestParam(required = false) q: String?,
        @RequestParam(required = false) categoryId: UUID?,
        @RequestParam(required = false) paid: Boolean?,
        @RequestParam(defaultValue = "0") page: Int,
        @RequestParam(defaultValue = "20") size: Int
    ) = service.list(
        q, categoryId, paid,
        PageRequest.of(page.coerceAtLeast(0), size.coerceIn(1, 100), Sort.by("createdAt").descending())
    )

    @GetMapping("/popular")
    fun popular(@RequestParam(defaultValue = "10") limit: Int) = service.popular(limit)

    @GetMapping("/recommended")
    fun recommended(@RequestParam(defaultValue = "10") limit: Int) = service.popular(limit)

    /** Muallif nomiga bosilganda: shu muallifning barcha kitoblari. */
    @GetMapping("/by-author")
    fun byAuthor(
        @RequestParam author: String,
        @RequestParam(defaultValue = "0") page: Int,
        @RequestParam(defaultValue = "20") size: Int
    ) = service.byAuthor(
        author,
        PageRequest.of(page.coerceAtLeast(0), size.coerceIn(1, 100), Sort.by("createdAt").descending())
    )

    /** Bosh sahifa tepasidagi kitob turlari. */
    @GetMapping("/types")
    fun types(): List<String> = BookType.values().map { it.name }

    @GetMapping("/by-type")
    fun byType(
        @RequestParam type: String,
        @RequestParam(defaultValue = "0") page: Int,
        @RequestParam(defaultValue = "20") size: Int
    ): org.springframework.data.domain.Page<BookViewDto> {
        val parsed = runCatching { BookType.valueOf(type.trim().uppercase()) }
            .getOrElse { throw ApiException.badRequest("INVALID_BOOK_TYPE", "type: DARSLIK, ADABIY yoki QOSHIMCHA") }
        return service.byType(
            parsed,
            PageRequest.of(page.coerceAtLeast(0), size.coerceIn(1, 100), Sort.by("createdAt").descending())
        )
    }

    @GetMapping("/{id}")
    fun get(@PathVariable id: UUID) = service.get(id)

    @PostMapping("/{id}/purchase")
    fun purchase(@PathVariable id: UUID) = service.purchase(CurrentUser.id(), id)

    @GetMapping("/{id}/read")
    fun read(@PathVariable id: UUID) = service.mediaUrls(CurrentUser.id(), id)

    @GetMapping("/{id}/audio")
    fun audio(@PathVariable id: UUID) = service.mediaUrls(CurrentUser.id(), id)

    @GetMapping("/{id}/media")
    fun media(@PathVariable id: UUID) = service.mediaUrls(CurrentUser.id(), id)

    @PostMapping("/{id}/favorite")
    fun favorite(@PathVariable id: UUID): Map<String, String> {
        service.toggleFavorite(id)
        return mapOf("status" to "ok")
    }

    @PostMapping("/{id}/view")
    fun view(@PathVariable id: UUID): Map<String, String> {
        service.recordView(id)
        return mapOf("status" to "ok")
    }

    @GetMapping("/{id}/access")
    fun checkAccess(@PathVariable id: UUID) = service.accessInfo(CurrentUser.id(), id)

    @PatchMapping("/{id}/progress")
    fun progress(@PathVariable id: UUID, @RequestBody req: ProgressRequest) =
        service.updateProgress(id, req.page, req.percent, req.bookmark)
}

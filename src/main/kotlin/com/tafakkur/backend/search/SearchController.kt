package com.tafakkur.backend.search

import com.tafakkur.backend.catalog.BookService
import com.tafakkur.backend.config.SettingService
import com.tafakkur.backend.security.CurrentUser
import org.springframework.data.domain.PageRequest
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import org.springframework.transaction.annotation.Transactional

@RestController
@RequestMapping("/api/v1/search")
class SearchController(
    private val history: SearchQueryRepository,
    private val books: BookService,
    private val settings: SettingService
) {
    @GetMapping
    @Transactional
    fun search(
        @RequestParam q: String,
        @RequestParam(defaultValue = "0") page: Int,
        @RequestParam(defaultValue = "20") size: Int
    ): Map<String, Any> {
        if (q.trim().length >= 2) {
            history.save(SearchQuery(query = q.trim(), userId = runCatching { CurrentUser.id() }.getOrNull()))
        }
        return mapOf(
            "results" to books.list(q, null, null, PageRequest.of(page.coerceAtLeast(0), size.coerceIn(1, 100))).content,
            "query" to q
        )
    }

    @GetMapping("/trending")
    fun trending(@RequestParam(defaultValue = "10") limit: Int) =
        history.trending(settings.long("search_trending_days").toInt(), PageRequest.of(0, limit.coerceIn(1, 50)))

    @GetMapping("/suggest")
    fun suggest(@RequestParam q: String) = history.suggest(q.trim(), 10)
}

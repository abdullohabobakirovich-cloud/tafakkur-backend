package com.tafakkur.backend.search

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Table
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import org.springframework.stereotype.Repository
import java.time.Instant

@Entity
@Table(name = "search_queries")
class SearchQuery(
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    var id: Long = 0,

    @Column(nullable = false)
    var query: String = "",

    @Column(name = "user_id")
    var userId: java.util.UUID? = null,

    @Column(name = "created_at", nullable = false, updatable = false)
    var createdAt: Instant = Instant.now()
)

interface TrendingQuery {
    val query: String
    val cnt: Long
}

@Repository
interface SearchQueryRepository : JpaRepository<SearchQuery, Long> {
    @Query(
        value = """
            SELECT lower(btrim(query)) AS query, COUNT(*) AS cnt
            FROM search_queries
            WHERE created_at > now() - make_interval(days => :days)
              AND char_length(btrim(query)) >= 2
            GROUP BY lower(btrim(query))
            ORDER BY cnt DESC
        """,
        nativeQuery = true
    )
    fun trending(@Param("days") days: Int, pageable: Pageable): List<TrendingQuery>

    @Query(
        value = """
            SELECT DISTINCT lower(btrim(query)) AS query
            FROM search_queries
            WHERE lower(btrim(query)) LIKE lower(:prefix || '%')
            ORDER BY query
            LIMIT :lim
        """,
        nativeQuery = true
    )
    fun suggest(@Param("prefix") prefix: String, @Param("lim") lim: Int): List<String>
}

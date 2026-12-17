package com.tafakkur.backend.catalog

import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import org.springframework.stereotype.Repository
import java.util.UUID

@Repository
interface BookRepository : JpaRepository<Book, UUID> {
    @Query(
        """
        select b from Book b
        where b.isPublished = true
          and (:q is null or :q = ''
               or lower(b.title) like lower(concat('%', :q, '%'))
               or lower(b.author) like lower(concat('%', :q, '%'))
               or (b.description is not null and lower(b.description) like lower(concat('%', :q, '%'))))
          and (:categoryId is null or b.category.id = :categoryId)
          and (:paid is null or b.isPaid = :paid)
        """
    )
    fun search(
        @Param("q") q: String?,
        @Param("categoryId") categoryId: UUID?,
        @Param("paid") paid: Boolean?,
        pageable: Pageable
    ): Page<Book>

    @Query(
        value = """
            SELECT b.* FROM books b
            LEFT JOIN book_views v ON v.book_id = b.id AND v.viewed_at > now() - interval '7 days'
            WHERE b.is_published
            GROUP BY b.id
            ORDER BY COUNT(v.id) DESC, b.created_at DESC
            LIMIT :lim
        """,
        nativeQuery = true
    )
    fun findPopular(@Param("lim") lim: Int): List<Book>

    @Query(
        """
        select b from Book b
        where b.isPublished = true and lower(b.author) = lower(:author)
        """
    )
    fun findByAuthor(@Param("author") author: String, pageable: Pageable): Page<Book>

    @Query(
        """
        select b from Book b
        where b.isPublished = true and b.bookType = :type
        """
    )
    fun findByBookType(@Param("type") type: BookType, pageable: Pageable): Page<Book>
}

@Repository
interface CategoryRepository : JpaRepository<Category, UUID> {
    fun findByNameIgnoreCase(name: String): Category?
}

@Repository
interface TagRepository : JpaRepository<Tag, UUID> {
    fun findByNameIgnoreCase(name: String): Tag?
}

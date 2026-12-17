package com.tafakkur.backend.catalog

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.FetchType
import jakarta.persistence.Id
import jakarta.persistence.JoinColumn
import jakarta.persistence.JoinTable
import jakarta.persistence.ManyToMany
import jakarta.persistence.ManyToOne
import jakarta.persistence.Table
import java.time.Instant
import java.util.UUID

enum class TtsStatus { NONE, QUEUED, READY, FAILED }

/** Bosh sahifadagi kitob turlari: darslik, adabiy va qo'shimcha kitoblar. */
enum class BookType { DARSLIK, ADABIY, QOSHIMCHA }

@Entity
@Table(name = "categories")
class Category(
    @Id var id: UUID = UUID.randomUUID(),

    @Column(nullable = false, unique = true)
    var name: String = "",

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "parent_id")
    var parent: Category? = null
)

@Entity
@Table(name = "tags")
class Tag(
    @Id var id: UUID = UUID.randomUUID(),

    @Column(nullable = false, unique = true)
    var name: String = ""
)

@Entity
@Table(name = "books")
class Book(
    @Id var id: UUID = UUID.randomUUID(),

    @Column(nullable = false)
    var title: String = "",

    @Column(nullable = false)
    var author: String = "",

    @Column(columnDefinition = "text")
    var description: String? = null,

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "category_id")
    var category: Category? = null,

    @Enumerated(EnumType.STRING)
    @Column(name = "book_type", nullable = false)
    var bookType: BookType = BookType.ADABIY,

    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(
        name = "book_tags",
        joinColumns = [JoinColumn(name = "book_id")],
        inverseJoinColumns = [JoinColumn(name = "tag_id")]
    )
    var tags: MutableSet<Tag> = mutableSetOf(),

    @Column(name = "cover_key")
    var coverKey: String? = null,

    @Column(name = "pdf_key")
    var pdfKey: String? = null,

    @Column(name = "audio_key")
    var audioKey: String? = null,

    @Column(name = "film_key")
    var filmKey: String? = null,

    /** Telegram kanalidagi video havolasi — ilova ichidagi pleerga uzatiladi. */
    @Column(name = "film_url", length = 500)
    var filmUrl: String? = null,

    @Column(name = "cartoon_key")
    var cartoonKey: String? = null,

    @Enumerated(EnumType.STRING)
    @Column(name = "tts_status", nullable = false)
    var ttsStatus: TtsStatus = TtsStatus.NONE,

    @Column(name = "is_paid", nullable = false)
    var isPaid: Boolean = false,

    @Column(name = "price_coins", nullable = false)
    var priceCoins: Long = 0,

    @Column(name = "premium_only", nullable = false)
    var premiumOnly: Boolean = false,

    @Column(name = "is_published", nullable = false)
    var isPublished: Boolean = true,

    @Column(name = "rating_avg", nullable = false, insertable = false, updatable = false)
    var ratingAvg: Double = 0.0,

    @Column(name = "rating_count", nullable = false, insertable = false, updatable = false)
    var ratingCount: Int = 0,

    @Column(name = "search_document", insertable = false, updatable = false, columnDefinition = "tsvector")
    var searchDocument: String? = null,

    @Column(name = "created_at", nullable = false, updatable = false)
    var createdAt: Instant = Instant.now()
)

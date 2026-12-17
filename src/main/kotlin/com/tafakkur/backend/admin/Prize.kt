package com.tafakkur.backend.admin

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.Table
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.stereotype.Repository
import java.time.Instant
import java.util.UUID

@Entity
@Table(name = "prizes")
class Prize(
    @Id var id: UUID = UUID.randomUUID(),

    @Column(nullable = false)
    var title: String = "",

    @Column(columnDefinition = "text")
    var description: String? = null,

    @Column(name = "required_referrals", nullable = false)
    var requiredReferrals: Int = 0,

    @Column(nullable = false)
    var stock: Int = 0,

    @Column(name = "image_key")
    var imageKey: String? = null,

    @Column(name = "is_active", nullable = false)
    var isActive: Boolean = true,

    @Column(name = "created_at", nullable = false, updatable = false)
    var createdAt: Instant = Instant.now()
)

@Repository
interface PrizeRepository : JpaRepository<Prize, UUID> {
    fun findByIsActiveTrueOrderByRequiredReferralsAsc(): List<Prize>
}

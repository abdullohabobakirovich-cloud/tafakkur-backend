package com.tafakkur.backend.wallet

import com.tafakkur.backend.user.AppUser
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.FetchType
import jakarta.persistence.Id
import jakarta.persistence.JoinColumn
import jakarta.persistence.ManyToOne
import jakarta.persistence.Table
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.stereotype.Repository
import java.time.Instant
import java.util.UUID

@Entity
@Table(name = "premium_plans")
class PremiumPlan(
    @Id var id: UUID = UUID.randomUUID(),

    @Column(nullable = false, unique = true)
    var code: String = "",

    @Column(nullable = false)
    var name: String = "",

    @Column(name = "price_coins", nullable = false)
    var priceCoins: Long = 0,

    @Column(name = "duration_days", nullable = false)
    var durationDays: Int = 30,

    @Column(name = "is_active", nullable = false)
    var isActive: Boolean = true
)

@Entity
@Table(name = "user_premium")
class UserPremium(
    @Id var id: UUID = UUID.randomUUID(),

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id")
    var user: AppUser = AppUser(),

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "plan_id")
    var plan: PremiumPlan? = null,

    @Column(name = "starts_at", nullable = false)
    var startsAt: Instant = Instant.now(),

    @Column(name = "expires_at", nullable = false)
    var expiresAt: Instant = Instant.now(),

    @Column(nullable = false)
    var source: String = "PURCHASE"
)

@Repository
interface PremiumPlanRepository : JpaRepository<PremiumPlan, UUID> {
    fun findByCode(code: String): PremiumPlan?
    fun findByIsActiveTrue(): List<PremiumPlan>
}

@Repository
interface UserPremiumRepository : JpaRepository<UserPremium, UUID> {
    fun findTopByUserIdOrderByExpiresAtDesc(userId: UUID): UserPremium?
}

package com.tafakkur.backend.referral

import com.tafakkur.backend.user.AppUser
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.FetchType
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.JoinColumn
import jakarta.persistence.ManyToOne
import jakarta.persistence.Table
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.stereotype.Repository
import java.time.Instant
import java.util.UUID

@Entity
@Table(name = "referral_rewards")
class ReferralReward(
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    var id: Long = 0,

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "referrer_id")
    var referrer: AppUser = AppUser(),

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "referred_user_id")
    var referredUser: AppUser = AppUser(),

    @Column(name = "promo_code", nullable = false)
    var promoCode: String = "",

    @Column(nullable = false)
    var coins: Long = 0,

    @Column(name = "created_at", nullable = false, updatable = false)
    var createdAt: Instant = Instant.now()
)

interface TopReferrerProjection {
    val publicId: Int
    val fullName: String
    val referralCount: Long
    val earnedCoins: Long
}

@Repository
interface ReferralRewardRepository : JpaRepository<ReferralReward, Long> {
    fun countByReferrerId(referrerId: UUID): Long
    fun findByReferrerId(referrerId: UUID): List<ReferralReward>

    @Query(
        value = """
            SELECT u.public_id AS publicId, u.full_name AS fullName,
                   COUNT(rr.id) AS referralCount, COALESCE(SUM(rr.coins), 0) AS earnedCoins
            FROM referral_rewards rr
            JOIN users u ON u.id = rr.referrer_id
            GROUP BY u.public_id, u.full_name
            ORDER BY referralCount DESC, earnedCoins DESC
        """,
        nativeQuery = true
    )
    fun topReferrers(pageable: Pageable): List<TopReferrerProjection>
}

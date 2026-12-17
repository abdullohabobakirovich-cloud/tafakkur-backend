package com.tafakkur.backend.wallet

import com.tafakkur.backend.user.AppUser
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.FetchType
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.JoinColumn
import jakarta.persistence.ManyToOne
import jakarta.persistence.Table
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.stereotype.Repository
import java.time.Instant

enum class CoinTxType {
    SIGNUP_BONUS, REFERRAL_BONUS, PAYMENT_TOPUP,
    BOOK_PURCHASE, PREMIUM_PURCHASE, ADMIN_GIFT, REFUND, DAILY_LOGIN_BONUS
}

@Entity
@Table(name = "coin_transactions")
class CoinTransaction(
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    var id: Long = 0,

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id")
    var user: AppUser = AppUser(),

    @Column(nullable = false)
    var amount: Long = 0,

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    var type: CoinTxType = CoinTxType.SIGNUP_BONUS,

    @Column(name = "balance_after", nullable = false)
    var balanceAfter: Long = 0,

    @Column(name = "reference_id")
    var referenceId: String? = null,

    var description: String? = null,

    @Column(name = "created_at", nullable = false, updatable = false)
    var createdAt: Instant = Instant.now()
)

@Repository
interface CoinTransactionRepository : JpaRepository<CoinTransaction, Long> {
    fun findByUserIdOrderByCreatedAtDesc(userId: java.util.UUID): List<CoinTransaction>
}

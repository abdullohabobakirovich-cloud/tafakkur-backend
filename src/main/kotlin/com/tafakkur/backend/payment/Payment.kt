package com.tafakkur.backend.payment

import com.tafakkur.backend.user.AppUser
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.LockModeType
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.FetchType
import jakarta.persistence.Id
import jakarta.persistence.JoinColumn
import jakarta.persistence.ManyToOne
import jakarta.persistence.Table
import org.hibernate.annotations.JdbcTypeCode
import org.hibernate.type.SqlTypes
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Lock
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import org.springframework.stereotype.Repository
import java.time.Instant
import java.util.UUID

enum class PaymentStatus { PENDING, SUCCESS, FAILED, REFUNDED }

@Entity
@Table(name = "payments")
class Payment(
    @Id var id: UUID = UUID.randomUUID(),

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id")
    var user: AppUser = AppUser(),

    @Column(nullable = false)
    var provider: String = "",

    @Column(name = "external_id")
    var externalId: String? = null,

    @Column(name = "amount_money", nullable = false)
    var amountMoney: Long = 0,

    @Column(name = "coins_granted", nullable = false)
    var coinsGranted: Long = 0,

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    var status: PaymentStatus = PaymentStatus.PENDING,

    @Column(name = "idempotency_key", nullable = false, unique = true)
    var idempotencyKey: String = "",

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "raw_payload", columnDefinition = "jsonb")
    var rawPayload: MutableMap<String, Any> = mutableMapOf(),

    @Column(name = "created_at", nullable = false, updatable = false)
    var createdAt: Instant = Instant.now(),

    @Column(name = "updated_at", nullable = false)
    var updatedAt: Instant = Instant.now()
)

@Repository
interface PaymentRepository : JpaRepository<Payment, UUID> {
    fun findByIdempotencyKey(key: String): Payment?
    fun findByProviderAndExternalId(provider: String, externalId: String): Payment?

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Payment p where p.id = :id")
    fun findByIdForUpdate(@Param("id") id: UUID): Payment?
}

package com.tafakkur.backend.user

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.FetchType
import jakarta.persistence.Id
import jakarta.persistence.JoinColumn
import jakarta.persistence.ManyToOne
import jakarta.persistence.Table
import java.time.Instant
import java.util.UUID

enum class Role { USER, ADMIN, SUPER_ADMIN }

@Entity
@Table(name = "users")
class AppUser(
    @Id
    var id: UUID = UUID.randomUUID(),

    @Column(name = "public_id", nullable = false, unique = true)
    var publicId: Int = 0,

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    var role: Role = Role.USER,

    @Column(nullable = false, unique = true)
    var phone: String = "",

    @Column(unique = true)
    var email: String? = null,

    @Column(name = "password_hash", nullable = false)
    var passwordHash: String = "",

    @Column(name = "full_name", nullable = false)
    var fullName: String = "",

    @Column(name = "avatar_key")
    var avatarKey: String? = null,

    @Column(nullable = false)
    var coins: Long = 0,

    @Column(name = "referral_code", nullable = false, unique = true, length = 16)
    var referralCode: String = "",

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "referred_by")
    var referredBy: AppUser? = null,

    @Column(name = "is_blocked", nullable = false)
    var isBlocked: Boolean = false,

    @Column(name = "last_login_at")
    var lastLoginAt: Instant? = null,

    @Column(name = "bonus_streak", nullable = false)
    var bonusStreak: Int = 0,

    @Column(name = "last_bonus_date")
    var lastBonusDate: java.time.LocalDate? = null,

    @Column(name = "new_book_notifications", nullable = false)
    var newBookNotifications: Boolean = true,

    @Column(name = "created_at", nullable = false, updatable = false)
    var createdAt: Instant = Instant.now(),

    @Column(name = "updated_at", nullable = false)
    var updatedAt: Instant = Instant.now()
)

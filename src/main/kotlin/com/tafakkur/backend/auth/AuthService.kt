package com.tafakkur.backend.auth

import com.tafakkur.backend.common.ApiException
import com.tafakkur.backend.referral.ReferralService
import com.tafakkur.backend.security.JwtService
import com.tafakkur.backend.user.AppUser
import com.tafakkur.backend.user.IdSequenceService
import com.tafakkur.backend.user.UserRepository
import com.tafakkur.backend.wallet.DailyBonusService
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.time.Instant
import java.util.UUID

@Service
class AuthService(
    private val users: UserRepository,
    private val ids: IdSequenceService,
    private val encoder: PasswordEncoder,
    private val jwt: JwtService,
    private val refreshRepo: RefreshTokenRepository,
    private val referral: ReferralService,
    private val dailyBonus: DailyBonusService
) {
    @Transactional
    fun register(req: RegisterRequest): AuthResponse {
        val phone = req.phone.trim()
        if (users.existsByPhone(phone)) {
            throw ApiException.conflict("PHONE_ALREADY_EXISTS", "Bu telefon allaqachon ro'yxatdan o'tgan")
        }

        val user = AppUser(
            publicId = ids.nextUserPublicId(),
            phone = phone,
            email = req.email?.trim()?.ifBlank { null },
            passwordHash = encoder.encode(req.password),
            fullName = req.fullName.trim(),
            referralCode = referral.generateUniqueCode()
        )
        // ID oldindan berilgani uchun saveAndFlush merge qiladi — boshqariladigan nusxani ishlatamiz
        val saved = users.saveAndFlush(user)
        referral.applyOnRegister(saved, req.promoCode)

        return issueTokens(saved)
    }

    @Transactional
    fun login(req: LoginRequest): AuthResponse {
        val user = users.findByPhone(req.phone.trim())
            ?: throw ApiException.unauthorized(message = "Telefon yoki parol noto'g'ri")
        if (!encoder.matches(req.password, user.passwordHash)) {
            throw ApiException.unauthorized(message = "Telefon yoki parol noto'g'ri")
        }
        if (user.isBlocked) throw ApiException.forbidden("Hisobingiz bloklangan")

        dailyBonus.claimOnLogin(user.id)
        user.lastLoginAt = Instant.now()
        return issueTokens(user)
    }

    @Transactional
    fun refresh(req: RefreshRequest): AuthResponse {
        val stored = refreshRepo.findByTokenHash(sha256(req.refreshToken))
            ?: throw ApiException.unauthorized("INVALID_REFRESH", "Refresh token noto'g'ri")
        if (stored.revokedAt != null || stored.expiresAt < Instant.now()) {
            throw ApiException.unauthorized("INVALID_REFRESH", "Refresh token muddati tugagan")
        }
        val user = stored.user
        if (user.isBlocked) throw ApiException.forbidden("Hisobingiz bloklangan")

        stored.revokedAt = Instant.now()
        return issueTokens(user)
    }

    @Transactional
    fun logout(refreshToken: String) {
        refreshRepo.findByTokenHash(sha256(refreshToken))?.let {
            it.revokedAt = Instant.now()
        }
    }

    private fun issueTokens(user: AppUser): AuthResponse {
        val access = jwt.generateAccessToken(user.id.toString(), user.role.name)
        val refresh = jwt.generateRefreshToken(user.id.toString())
        refreshRepo.save(
            RefreshToken(
                user = user,
                tokenHash = sha256(refresh),
                expiresAt = Instant.now().plusSeconds(jwt.refreshTtlSeconds())
            )
        )
        return AuthResponse(access, refresh, user.toView())
    }

    private fun sha256(value: String): String =
        MessageDigest.getInstance("SHA-256")
            .digest(value.toByteArray(StandardCharsets.UTF_8))
            .joinToString("") { "%02x".format(it.toInt() and 0xff) }

    private fun AppUser.toView() = UserView(
        publicId = publicId,
        phone = phone,
        fullName = fullName,
        avatarUrl = avatarKey,
        coins = coins,
        referralCode = referralCode,
        role = role.name,
        isBlocked = isBlocked
    )

    private fun JwtService.refreshTtlSeconds(): Long = 14L * 86_400
}

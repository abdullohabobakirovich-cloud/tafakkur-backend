package com.tafakkur.backend.referral

import com.tafakkur.backend.common.ApiException
import com.tafakkur.backend.config.SettingService
import com.tafakkur.backend.user.AppUser
import com.tafakkur.backend.user.UserRepository
import com.tafakkur.backend.wallet.CoinService
import com.tafakkur.backend.wallet.CoinTxType
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.security.SecureRandom
import java.util.UUID

@Service
class ReferralService(
    private val userRepo: UserRepository,
    private val rewardRepo: ReferralRewardRepository,
    private val coinService: CoinService,
    private val settings: SettingService
) {
    private val random = SecureRandom()
    private val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"

    fun generateUniqueCode(): String {
        val length = settings.long("referral_code_length").toInt().coerceAtLeast(6)
        while (true) {
            val suffix = (1..length - 3).map { alphabet[random.nextInt(alphabet.length)] }.joinToString("")
            val code = "TAF$suffix"
            if (userRepo.findByReferralCode(code) == null) return code
        }
    }

    /** Ro'yxatdan o'tish paytida kodni qo'llaydi. Faqat AuthService ichida chaqiriladi. */
    @Transactional
    fun applyOnRegister(newUser: AppUser, promoCode: String?) {
        val bonus = settings.long("referral_bonus_coins")

        if (!promoCode.isNullOrBlank()) {
            val referrer = userRepo.findByReferralCode(promoCode.trim().uppercase())
                ?: throw ApiException.badRequest("PROMO_CODE_INVALID", "Promo kod noto'g'ri")

            if (referrer.id == newUser.id) {
                throw ApiException.badRequest("SELF_REFERRAL_FORBIDDEN", "O'zingizni referal qilolmaysiz")
            }

            rewardRepo.save(
                ReferralReward(
                    referrer = referrer,
                    referredUser = newUser,
                    promoCode = referrer.referralCode,
                    coins = bonus
                )
            )
            coinService.apply(
                referrer.id,
                bonus,
                CoinTxType.REFERRAL_BONUS,
                referenceId = newUser.id.toString(),
                description = "Referal mukofoti: ${newUser.publicId}"
            )
        }

        val signupBonus = settings.long("signup_bonus_coins")
        if (signupBonus > 0) {
            coinService.apply(
                newUser.id,
                signupBonus,
                CoinTxType.SIGNUP_BONUS,
                description = "Xush kelibsiz bonuslari"
            )
        }
    }

    @Transactional(readOnly = true)
    fun stats(userId: UUID): ReferralStats {
        val user = userRepo.findById(userId).orElseThrow { ApiException.notFound() }
        return ReferralStats(
            code = user.referralCode,
            count = rewardRepo.countByReferrerId(userId),
            earnedCoins = rewardRepo.findByReferrerId(userId).sumOf { it.coins }
        )
    }
}

data class ReferralStats(val code: String, val count: Long, val earnedCoins: Long)

package com.tafakkur.backend.wallet

import com.tafakkur.backend.common.ApiException
import com.tafakkur.backend.config.SettingService
import com.tafakkur.backend.user.AppUser
import com.tafakkur.backend.user.UserRepository
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit
import java.util.UUID

/** Har kuni bir marta olinadigan tanga bonus. 2 kun ketma-ket kirmasa ketma-ketlik 1-kunga qaytadi. */
@Service
class DailyBonusService(
    private val users: UserRepository,
    private val coins: CoinService,
    private val settings: SettingService
) {
    @Transactional
    fun claim(userId: UUID): Map<String, Any?> {
        val user = users.findByIdForUpdate(userId)
            ?: throw ApiException.notFound("USER_NOT_FOUND", "Foydalanuvchi topilmadi")
        val today = LocalDate.now(ZoneOffset.UTC)
        if (user.lastBonusDate == today) {
            throw ApiException.conflict("DAILY_BONUS_ALREADY_CLAIMED", "Bugunlik bonus allaqachon olingan")
        }
        val maxDay = settings.long("daily_bonus_max_day").coerceAtLeast(1).toInt()
        val streak = if (canContinue(user.lastBonusDate, today)) {
            (user.bonusStreak + 1).coerceAtMost(maxDay)
        } else {
            1
        }
        val amount = amountFor(streak)
        user.bonusStreak = streak
        user.lastBonusDate = today
        user.updatedAt = Instant.now()
        val balance = coins.apply(
            userId = userId,
            amount = amount,
            type = CoinTxType.DAILY_LOGIN_BONUS,
            description = "Kunlik bonus — $streak-kun"
        )
        return mapOf(
            "amount" to amount,
            "streak" to streak,
            "balance" to balance,
            "claimedDate" to today.toString(),
            "nextAmount" to amountFor(if (streak >= maxDay) maxDay else streak + 1)
        )
    }

    /** Login paytida avtomatik beriladi; bugun olingan bo'lsa hech narsa qilmaydi. */
    @Transactional
    fun claimOnLogin(userId: UUID) {
        val user = users.findById(userId).orElse(null) ?: return
        if (user.lastBonusDate == LocalDate.now(ZoneOffset.UTC)) return
        claim(userId)
    }

    @Transactional(readOnly = true)
    fun status(userId: UUID): Map<String, Any?> {
        val user = users.findById(userId).orElseThrow { ApiException.notFound() }
        val today = LocalDate.now(ZoneOffset.UTC)
        val maxDay = settings.long("daily_bonus_max_day").coerceAtLeast(1).toInt()
        val claimed = user.lastBonusDate == today
        val nextStreak = when {
            claimed -> user.bonusStreak
            canContinue(user.lastBonusDate, today) -> (user.bonusStreak + 1).coerceAtMost(maxDay)
            else -> 1
        }
        return mapOf(
            "claimedToday" to claimed,
            "streak" to user.bonusStreak,
            "lastBonusDate" to user.lastBonusDate?.toString(),
            "nextStreak" to nextStreak,
            "nextAmount" to amountFor(nextStreak),
            "maxDay" to maxDay
        )
    }

    /** Ketma-ketlik faqat o'tkazib yuborish kunlari soni [grace] dan oshmaganda davom etadi. */
    private fun canContinue(last: java.time.LocalDate?, today: java.time.LocalDate): Boolean {
        if (last == null) return false
        val grace = settings.long("daily_bonus_grace_days").coerceAtLeast(1)
        val gap = ChronoUnit.DAYS.between(last, today)
        return gap in 1..grace
    }

    private fun amountFor(streak: Int): Long {
        val base = settings.long("daily_bonus_base_coins")
        val step = settings.long("daily_bonus_step_coins")
        return base + (streak - 1).coerceAtLeast(0) * step
    }
}

package com.tafakkur.backend.user

import com.tafakkur.backend.common.ApiException
import com.tafakkur.backend.config.StorageService
import com.tafakkur.backend.referral.ReferralService
import com.tafakkur.backend.security.CurrentUser
import com.tafakkur.backend.wallet.CoinService
import com.tafakkur.backend.wallet.DailyBonusService
import jakarta.validation.Valid
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PatchMapping
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.multipart.MultipartFile

data class ProfileUpdate(val fullName: String? = null, val avatarKey: String? = null)
data class PasswordUpdate(
    @field:NotBlank val oldPassword: String,
    @field:NotBlank @field:Size(min = 6) val newPassword: String
)
data class CoinTxView(val amount: Long, val type: String, val balanceAfter: Long, val description: String?, val createdAt: String)

@RestController
@RequestMapping("/api/v1/me")
class UserController(
    private val users: UserRepository,
    private val encoder: PasswordEncoder,
    private val storage: StorageService,
    private val coins: CoinService,
    private val referral: ReferralService,
    private val books: com.tafakkur.backend.catalog.BookService,
    private val dailyBonus: DailyBonusService
) {
    @GetMapping
    fun me() = users.findById(CurrentUser.id()).orElseThrow { ApiException.notFound() }.view()

    @PatchMapping
    @Transactional
    fun update(@Valid @RequestBody req: ProfileUpdate) = users.findByIdForUpdate(CurrentUser.id())?.let {
        req.fullName?.takeIf { it.isNotBlank() }?.let { v -> it.fullName = v.trim() }
        req.avatarKey?.let { v -> it.avatarKey = v }
        it.view()
    } ?: throw ApiException.notFound()

    @PostMapping("/avatar")
    @Transactional
    fun avatar(@RequestParam("file") file: MultipartFile): Map<String, String> {
        val user = users.findByIdForUpdate(CurrentUser.id()) ?: throw ApiException.notFound()
        val key = storage.store(file, "avatar")
        user.avatarKey = key
        return mapOf("avatarKey" to key)
    }

    @PatchMapping("/password")
    @Transactional
    fun password(@Valid @RequestBody req: PasswordUpdate): Map<String, String> {
        val user = users.findByIdForUpdate(CurrentUser.id()) ?: throw ApiException.notFound()
        if (!encoder.matches(req.oldPassword, user.passwordHash)) {
            throw ApiException.badRequest("WRONG_PASSWORD", "Eski parol noto'g'ri")
        }
        user.passwordHash = encoder.encode(req.newPassword)
        return mapOf("status" to "ok")
    }

    @GetMapping("/referral")
    fun myReferral() = referral.stats(CurrentUser.id())

    @GetMapping("/library")
    fun library() = books.myLibrary()

    @GetMapping("/transactions")
    fun transactions() = coins.history(CurrentUser.id()).map {
        CoinTxView(it.amount, it.type.name, it.balanceAfter, it.description, it.createdAt.toString())
    }

    @GetMapping("/daily-bonus")
    fun dailyBonusStatus() = dailyBonus.status(CurrentUser.id())

    @PostMapping("/daily-bonus")
    fun claimDailyBonus() = dailyBonus.claim(CurrentUser.id())

    private fun AppUser.view() = mapOf(
        "publicId" to publicId,
        "phone" to phone,
        "fullName" to fullName,
        "avatarUrl" to avatarKey,
        "coins" to coins,
        "referralCode" to referralCode,
        "role" to role.name,
        "isBlocked" to isBlocked,
        "bonusStreak" to bonusStreak,
        "lastBonusDate" to lastBonusDate?.toString()
    )
}

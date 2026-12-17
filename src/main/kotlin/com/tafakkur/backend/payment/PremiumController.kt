package com.tafakkur.backend.payment

import com.tafakkur.backend.common.ApiException
import com.tafakkur.backend.security.CurrentUser
import com.tafakkur.backend.user.UserRepository
import com.tafakkur.backend.wallet.CoinService
import com.tafakkur.backend.wallet.CoinTxType
import com.tafakkur.backend.wallet.PremiumPlanRepository
import com.tafakkur.backend.wallet.UserPremium
import com.tafakkur.backend.wallet.UserPremiumRepository
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import java.time.Instant
import java.util.UUID

data class PremiumPurchaseRequest(val planId: UUID)

@Service
class PremiumService(
    private val plans: PremiumPlanRepository,
    private val userPremium: UserPremiumRepository,
    private val users: UserRepository,
    private val coins: CoinService
) {
    @Transactional(readOnly = true)
    fun plans() = plans.findByIsActiveTrue().map {
        mapOf(
            "id" to it.id,
            "code" to it.code,
            "name" to it.name,
            "priceCoins" to it.priceCoins,
            "durationDays" to it.durationDays
        )
    }

    @Transactional
    fun purchase(userId: UUID, planId: UUID): Map<String, Any> {
        val plan = plans.findById(planId).orElseThrow { ApiException.notFound("PLAN_NOT_FOUND") }
        if (!plan.isActive) throw ApiException.badRequest("PLAN_INACTIVE", "Plan faol emas")

        coins.apply(
            userId = userId,
            amount = -plan.priceCoins,
            type = CoinTxType.PREMIUM_PURCHASE,
            referenceId = plan.id.toString(),
            description = "Premium: ${plan.name}"
        )

        val current = userPremium.findTopByUserIdOrderByExpiresAtDesc(userId)
        val now = Instant.now()
        val start = if (current != null && current.expiresAt > now) current.expiresAt else now
        val expires = start.plusSeconds(plan.durationDays * 86_400L)

        userPremium.save(
            UserPremium(
                user = users.findById(userId).orElseThrow { ApiException.notFound() },
                plan = plan,
                startsAt = start,
                expiresAt = expires
            )
        )
        return mapOf("expiresAt" to expires.toString(), "plan" to plan.name)
    }

    @Transactional(readOnly = true)
    fun mine(userId: UUID): Map<String, Any> {
        val current = userPremium.findTopByUserIdOrderByExpiresAtDesc(userId)
        return mapOf(
            "active" to (current != null && current.expiresAt > Instant.now()),
            "expiresAt" to (current?.expiresAt?.toString() ?: "-")
        )
    }
}

@RestController
@RequestMapping("/api/v1/premium")
class PremiumController(private val service: PremiumService) {
    @GetMapping("/plans")
    fun plans() = service.plans()

    @PostMapping("/purchase")
    fun purchase(@RequestBody req: PremiumPurchaseRequest) =
        service.purchase(CurrentUser.id(), req.planId)

    @GetMapping("/me")
    fun mine() = service.mine(CurrentUser.id())
}

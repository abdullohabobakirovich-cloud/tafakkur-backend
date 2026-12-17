package com.tafakkur.backend.referral

import org.springframework.data.domain.PageRequest
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api/v1")
class ReferralController(private val rewards: ReferralRewardRepository) {
    @GetMapping("/referrals/top")
    fun top(@RequestParam(defaultValue = "20") limit: Int) =
        rewards.topReferrers(PageRequest.of(0, limit.coerceIn(1, 100)))
}

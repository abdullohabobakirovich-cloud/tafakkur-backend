package com.tafakkur.backend.wallet

import com.tafakkur.backend.common.ApiException
import com.tafakkur.backend.user.AppUser
import com.tafakkur.backend.user.UserRepository
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

@Service
class CoinService(
    private val userRepo: UserRepository,
    private val txRepo: CoinTransactionRepository
) {
    /** Balansni qulflash orqali o'zgartiradi va harakatni jurnalga yozadi. */
    @Transactional
    fun apply(
        userId: UUID,
        amount: Long,
        type: CoinTxType,
        referenceId: String? = null,
        description: String? = null
    ): Long {
        require(amount != 0L) { "amount 0 bo'lishi mumkin emas" }
        val user = userRepo.findByIdForUpdate(userId)
            ?: throw ApiException.notFound("USER_NOT_FOUND", "Foydalanuvchi topilmadi")
        val next = user.coins + amount
        if (next < 0) {
            throw ApiException.badRequest("INSUFFICIENT_COINS", "Tangalar yetarli emas")
        }
        user.coins = next
        txRepo.save(
            CoinTransaction(
                user = user,
                amount = amount,
                type = type,
                balanceAfter = next,
                referenceId = referenceId,
                description = description
            )
        )
        return next
    }

    @Transactional(readOnly = true)
    fun history(userId: UUID) = txRepo.findByUserIdOrderByCreatedAtDesc(userId)
}

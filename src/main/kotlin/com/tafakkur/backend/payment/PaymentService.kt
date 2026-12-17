package com.tafakkur.backend.payment

import com.tafakkur.backend.common.ApiException
import com.tafakkur.backend.config.PaymentProperties
import com.tafakkur.backend.config.SettingService
import com.tafakkur.backend.security.CurrentUser
import com.tafakkur.backend.user.UserRepository
import com.tafakkur.backend.wallet.CoinService
import com.tafakkur.backend.wallet.CoinTxType
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.nio.charset.StandardCharsets
import java.time.Instant
import java.util.UUID
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

data class CreatePaymentRequest(val amountMoney: Long, val provider: String)
data class CreatePaymentResponse(val paymentId: UUID, val idempotencyKey: String, val payUrl: String)

data class WebhookRequest(
    val externalId: String,
    val status: String,
    val amountMoney: Long,
    val signature: String,
    val payload: Map<String, Any> = emptyMap()
)

@Service
class PaymentService(
    private val payments: PaymentRepository,
    private val users: UserRepository,
    private val coins: CoinService,
    private val settings: SettingService,
    private val props: PaymentProperties
) {
    @Transactional
    fun create(req: CreatePaymentRequest): CreatePaymentResponse {
        require(req.amountMoney > 0) { "Summa musbat bo'lishi kerak" }
        val user = users.findById(CurrentUser.id()).orElseThrow { ApiException.notFound() }
        val key = UUID.randomUUID().toString()
        val payment = Payment(
            user = user,
            provider = req.provider.uppercase(),
            amountMoney = req.amountMoney,
            idempotencyKey = key
        )
        payments.save(payment)
        return CreatePaymentResponse(
            payment.id,
            key,
            "https://pay.example.test/${payment.provider.lowercase()}/${payment.id}"
        )
    }

    /** Haqiqiy provayder keyinroq ulanadi: hozir HMAC imzosi va idempotency mexanizmi tayyor. */
    @Transactional
    fun webhook(provider: String, req: WebhookRequest): Map<String, String> {
        val expected = hmac("$provider|${req.externalId}|${req.amountMoney}|${req.status}")
        if (!constantTimeEquals(expected, req.signature)) {
            throw ApiException.unauthorized("BAD_SIGNATURE", "Webhook imzosi noto'g'ri")
        }
        if (req.status.uppercase() != "SUCCESS") return mapOf("status" to "IGNORED")

        val existing = payments.findByProviderAndExternalId(provider.uppercase(), req.externalId)
        if (existing != null && existing.status == PaymentStatus.SUCCESS) {
            return mapOf("status" to "ALREADY_PROCESSED")
        }

        val payment = existing ?: payments.findByIdempotencyKey(req.externalId)
            ?: throw ApiException.notFound("PAYMENT_NOT_FOUND", "To'lov topilmadi")

        val locked = payments.findByIdForUpdate(payment.id) ?: throw ApiException.notFound()
        if (locked.status == PaymentStatus.SUCCESS) return mapOf("status" to "ALREADY_PROCESSED")

        val rate = settings.long("money_to_coin_rate")
        val granted = (locked.amountMoney * rate).coerceAtLeast(1)
        locked.status = PaymentStatus.SUCCESS
        locked.externalId = req.externalId
        locked.coinsGranted = granted
        locked.rawPayload = req.payload.toMutableMap()
        locked.updatedAt = Instant.now()

        coins.apply(
            userId = locked.user.id,
            amount = granted,
            type = CoinTxType.PAYMENT_TOPUP,
            referenceId = locked.id.toString(),
            description = "To'lov: ${locked.provider}"
        )
        return mapOf("status" to "OK", "coinsGranted" to granted.toString())
    }

    @Transactional(readOnly = true)
    fun status(id: UUID): Map<String, Any> {
        val p = payments.findById(id).orElseThrow { ApiException.notFound("PAYMENT_NOT_FOUND") }
        return mapOf(
            "id" to p.id,
            "status" to p.status.name,
            "amountMoney" to p.amountMoney,
            "coinsGranted" to p.coinsGranted,
            "createdAt" to p.createdAt.toString()
        )
    }

    private fun hmac(data: String): String {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(props.webhookSecret.toByteArray(StandardCharsets.UTF_8), "HmacSHA256"))
        return mac.doFinal(data.toByteArray(StandardCharsets.UTF_8))
            .joinToString("") { "%02x".format(it.toInt() and 0xff) }
    }

    private fun constantTimeEquals(a: String, b: String): Boolean {
        if (a.length != b.length) return false
        var diff = 0
        for (i in a.indices) diff = diff or (a[i].code xor b[i].code)
        return diff == 0
    }
}

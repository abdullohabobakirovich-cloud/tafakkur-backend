package com.tafakkur.backend.config

import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Service
import java.nio.charset.StandardCharsets
import java.time.Instant
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/** Vaqt bilan cheklangan, imzolangan fayl havolalari (PDF/audio/video). */
@Service
class FileAccessService(
    @Value("\${security.jwt.secret}") private val secret: String
) {
    fun sign(key: String, ttlSeconds: Long = 3600): String {
        val exp = Instant.now().epochSecond + ttlSeconds
        return "/api/v1/files/$key?exp=$exp&sig=${hmac("$key|$exp")}"
    }

    fun valid(key: String, exp: Long, sig: String): Boolean {
        if (exp < Instant.now().epochSecond) return false
        return constantTimeEquals(hmac("$key|$exp"), sig)
    }

    private fun hmac(data: String): String {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(secret.toByteArray(StandardCharsets.UTF_8), "HmacSHA256"))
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

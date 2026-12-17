package com.tafakkur.backend.security

import com.tafakkur.backend.config.JwtProperties
import io.jsonwebtoken.Claims
import io.jsonwebtoken.Jwts
import io.jsonwebtoken.security.Keys
import org.springframework.stereotype.Service
import java.time.Instant
import java.util.Date
import java.util.UUID
import javax.crypto.SecretKey

@Service
class JwtService(private val props: JwtProperties) {
    private val key: SecretKey by lazy { Keys.hmacShaKeyFor(props.secret.toByteArray()) }

    fun generateAccessToken(userId: String, role: String = "USER"): String =
        build(userId, role, props.accessTokenMinutes * 60_000)

    fun generateRefreshToken(userId: String): String = build(userId, "USER", props.refreshTokenDays * 86_400_000)

    fun parse(token: String): Claims =
        Jwts.parser().verifyWith(key).build().parseSignedClaims(token).payload

    fun userId(token: String): String = parse(token).subject

    private fun build(userId: String, role: String, lifetimeMs: Long): String {
        val now = Instant.now()
        return Jwts.builder()
            .subject(userId)
            .id(UUID.randomUUID().toString())   // bir sekunddagi tokenlar farqli bo'lishi uchun
            .claim("role", role)
            .issuedAt(Date.from(now))
            .expiration(Date.from(now.plusMillis(lifetimeMs)))
            .signWith(key)
            .compact()
    }
}

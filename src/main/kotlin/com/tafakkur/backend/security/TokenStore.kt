package com.tafakkur.backend.security

import org.springframework.stereotype.Component
import java.util.concurrent.ConcurrentHashMap

/** Vaqtinchalik access-token revocation ro'yxati; keyin Redis/JTI bilan almashtiriladi. */
@Component
class TokenStore {
    private val revokedAccess = ConcurrentHashMap.newKeySet<String>()

    fun revoke(token: String) { revokedAccess.add(token) }

    fun isAccessTokenRevoked(token: String): Boolean = revokedAccess.contains(token)
}

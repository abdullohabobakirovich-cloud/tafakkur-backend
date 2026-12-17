package com.tafakkur.backend.config

import jakarta.persistence.EntityManager
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class SettingService(private val em: EntityManager) {
    @Transactional(readOnly = true)
    fun long(key: String): Long {
        val raw = em.createNativeQuery("SELECT value::text FROM app_settings WHERE key = :key")
            .setParameter("key", key)
            .resultList
            .firstOrNull()
            ?: throw IllegalStateException("Setting topilmadi: $key")
        return raw.toString().trim().trim('"').toLong()
    }
}

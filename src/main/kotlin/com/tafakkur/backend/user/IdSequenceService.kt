package com.tafakkur.backend.user

import jakarta.persistence.EntityManager
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class IdSequenceService(private val em: EntityManager) {
    @Transactional
    fun nextUserPublicId(): Int =
        (em.createNativeQuery("SELECT nextval('user_public_id_seq')").singleResult as Number).toInt()

    @Transactional
    fun nextAdminPublicId(): Int =
        (em.createNativeQuery("SELECT nextval('admin_public_id_seq')").singleResult as Number).toInt()
}

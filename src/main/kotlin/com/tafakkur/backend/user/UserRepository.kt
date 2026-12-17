package com.tafakkur.backend.user

import jakarta.persistence.LockModeType
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Lock
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import org.springframework.stereotype.Repository
import java.util.UUID

@Repository
interface UserRepository : JpaRepository<AppUser, UUID> {
    fun findByPhone(phone: String): AppUser?
    fun findByPublicId(publicId: Int): AppUser?
    fun existsByPhone(phone: String): Boolean
    fun findByReferralCode(code: String): AppUser?

    @Query("select u from AppUser u where u.newBookNotifications = true and u.isBlocked = false")
    fun findNotificationRecipients(): List<AppUser>

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from AppUser u where u.id = :id")
    fun findByIdForUpdate(@Param("id") id: UUID): AppUser?
}

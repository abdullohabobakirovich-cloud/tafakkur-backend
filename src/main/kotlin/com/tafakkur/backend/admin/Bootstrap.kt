package com.tafakkur.backend.admin

import com.tafakkur.backend.user.AppUser
import com.tafakkur.backend.user.Role
import com.tafakkur.backend.user.UserRepository
import org.springframework.beans.factory.annotation.Value
import org.springframework.boot.CommandLineRunner
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional

/** Super admin (public_id = 99) va boshlang'ich ma'lumotlarni yaratadi. */
@Component
class Bootstrap(
    private val users: UserRepository,
    private val encoder: PasswordEncoder,
    @Value("\${app.bootstrap.admin.phone:+998900000099}") private val phone: String,
    @Value("\${app.bootstrap.admin.password}") private val password: String,
    @Value("\${app.bootstrap.admin.full-name:Super Admin}") private val fullName: String
) : CommandLineRunner {

    @Transactional
    override fun run(vararg args: String) {
        if (users.findByPublicId(99) != null) return
        users.save(
            AppUser(
                publicId = 99,
                role = Role.SUPER_ADMIN,
                phone = phone.trim(),
                passwordHash = encoder.encode(password),
                fullName = fullName.trim(),
                referralCode = "TAFADMIN"
            )
        )
    }
}

package com.tafakkur.backend.auth

import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Pattern
import jakarta.validation.constraints.Size

data class RegisterRequest(
    @field:NotBlank val phone: String,
    @field:NotBlank @field:Size(min = 6, max = 100) val password: String,
    @field:NotBlank val fullName: String,
    val email: String? = null,
    @field:Pattern(regexp = "[A-Za-z0-9]{6,16}") val promoCode: String? = null
)

data class LoginRequest(
    @field:NotBlank val phone: String,
    @field:NotBlank val password: String
)

data class RefreshRequest(@field:NotBlank val refreshToken: String)

data class AuthResponse(
    val accessToken: String,
    val refreshToken: String,
    val user: UserView
)

data class UserView(
    val publicId: Int,
    val phone: String,
    val fullName: String,
    val avatarUrl: String?,
    val coins: Long,
    val referralCode: String,
    val role: String,
    val isBlocked: Boolean
)

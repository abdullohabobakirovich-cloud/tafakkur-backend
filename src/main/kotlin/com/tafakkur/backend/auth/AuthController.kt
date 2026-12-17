package com.tafakkur.backend.auth

import jakarta.validation.Valid
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api/v1/auth")
class AuthController(private val service: AuthService) {
    @PostMapping("/register")
    fun register(@Valid @RequestBody req: RegisterRequest) = service.register(req)

    @PostMapping("/login")
    fun login(@Valid @RequestBody req: LoginRequest) = service.login(req)

    @PostMapping("/refresh")
    fun refresh(@Valid @RequestBody req: RefreshRequest) = service.refresh(req)

    @PostMapping("/logout")
    fun logout(@RequestBody req: RefreshRequest) {
        service.logout(req.refreshToken)
    }
}

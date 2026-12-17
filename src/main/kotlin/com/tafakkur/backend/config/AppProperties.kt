package com.tafakkur.backend.config

import org.springframework.boot.context.properties.ConfigurationProperties
import org.springframework.context.annotation.Configuration

@Configuration
@ConfigurationProperties(prefix = "security.jwt")
class JwtProperties {
    var secret: String = ""
    var accessTokenMinutes: Long = 30
    var refreshTokenDays: Long = 14
}

@Configuration
@ConfigurationProperties(prefix = "app.storage")
class StorageProperties {
    var type: String = "local"
    var localPath: String = "./storage"
    var bucket: String = "tafakkur"
}

@Configuration
@ConfigurationProperties(prefix = "app.cors")
class CorsProperties {
    var allowedOrigins: List<String> = listOf("http://localhost:3000")
}

@Configuration
@ConfigurationProperties(prefix = "app.payment")
class PaymentProperties {
    var webhookSecret: String = ""
}

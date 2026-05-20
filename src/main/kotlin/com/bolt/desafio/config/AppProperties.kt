package com.bolt.desafio.config

import org.springframework.boot.context.properties.ConfigurationProperties

@ConfigurationProperties("app.viacep")
data class ViaCepProperties(
    val baseUrl: String = "https://viacep.com.br/ws",
    val timeoutMs: Long = 1500,
)

@ConfigurationProperties("app.security.seed-user")
data class SeedUserProperties(
    val email: String = "admin@desafio.local",
    val password: String = "admin123",
    val enabled: Boolean = true,
)

@ConfigurationProperties("app.address-verification")
data class AddressVerificationProperties(
    val batchSize: Int = 20,
    val schedulerPoolSize: Int = 2,
)

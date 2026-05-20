package com.bolt.desafio.adapter.outbound.security

import com.bolt.desafio.domain.model.AppUser
import com.bolt.desafio.domain.model.AppUserRole
import com.bolt.desafio.config.SeedUserProperties
import com.bolt.desafio.adapter.outbound.persistence.AppUserRepository
import org.slf4j.LoggerFactory
import org.springframework.boot.ApplicationArguments
import org.springframework.boot.ApplicationRunner
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional

@Component
class SeedUserInitializer(
    private val appUserRepository: AppUserRepository,
    private val passwordEncoder: PasswordEncoder,
    private val properties: SeedUserProperties,
) : ApplicationRunner {
    private val logger = LoggerFactory.getLogger(javaClass)

    @Transactional
    override fun run(args: ApplicationArguments) {
        val email = properties.email.trim().lowercase()
        if (appUserRepository.existsByEmailIgnoreCase(email)) {
            return
        }

        appUserRepository.save(
            AppUser(
                email = email,
                passwordHash = passwordEncoder.encode(properties.password).orEmpty(),
                role = AppUserRole.ADMIN,
                enabled = properties.enabled,
            ),
        )
        logger.info("Usuário semente criado email={}", email)
    }
}

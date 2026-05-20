package com.bolt.desafio.application.service

import com.bolt.desafio.application.port.inbound.AuthenticatedUserView
import com.bolt.desafio.application.port.inbound.AuthenticationUseCase
import org.springframework.stereotype.Service

@Service
class AuthenticationService : AuthenticationUseCase {
    override fun authenticatedUser(email: String, authorities: Collection<String>): AuthenticatedUserView =
        AuthenticatedUserView(
            email = email,
            authorities = authorities
                .filter { it.startsWith("ROLE_") }
                .sorted(),
        )
}

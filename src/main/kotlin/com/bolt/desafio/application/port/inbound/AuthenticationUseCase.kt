package com.bolt.desafio.application.port.inbound

data class AuthenticatedUserView(
    val email: String,
    val authorities: List<String>,
)

interface AuthenticationUseCase {
    fun authenticatedUser(email: String, authorities: Collection<String>): AuthenticatedUserView
}

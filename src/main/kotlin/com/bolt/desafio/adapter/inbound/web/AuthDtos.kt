package com.bolt.desafio.adapter.inbound.web

import io.swagger.v3.oas.annotations.media.Schema
import jakarta.validation.constraints.Email
import jakarta.validation.constraints.NotBlank

data class LoginRequest(
    @field:Email
    @field:NotBlank
    @Schema(example = "admin@desafio.local")
    val email: String,

    @field:NotBlank
    @Schema(example = "admin123")
    val password: String,
)

data class AuthenticatedUserResponse(
    val email: String,
    val authorities: List<String>,
)

package com.bolt.desafio.adapter.inbound.web

import com.bolt.desafio.application.port.inbound.AuthenticatedUserView
import com.bolt.desafio.application.port.inbound.AuthenticationUseCase
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import jakarta.servlet.http.HttpServletRequest
import jakarta.validation.Valid
import org.slf4j.LoggerFactory
import org.springframework.http.HttpStatus
import org.springframework.security.authentication.AuthenticationManager
import org.springframework.security.authentication.BadCredentialsException
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.security.core.Authentication
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.security.core.userdetails.UserDetails
import org.springframework.security.web.context.HttpSessionSecurityContextRepository
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api/v1/auth")
@Tag(name = "Autenticação", description = "Login por sessão com cookie HttpOnly")
class AuthController(
    private val authenticationManager: AuthenticationManager,
    private val authenticationUseCase: AuthenticationUseCase,
) {
    private val logger = LoggerFactory.getLogger(javaClass)

    @PostMapping("/login")
    @Operation(summary = "Autenticar usuário e criar sessão")
    fun login(
        @Valid @RequestBody request: LoginRequest,
        servletRequest: HttpServletRequest,
    ): AuthenticatedUserResponse {
        try {
            val authentication = authenticationManager.authenticate(
                UsernamePasswordAuthenticationToken(request.email.trim(), request.password),
            )
            persistSecurityContext(authentication, servletRequest)
            logger.info("Usuário autenticado email={}", authentication.name)
            return authentication.toResponse()
        } catch (ex: BadCredentialsException) {
            logger.warn("Tentativa de login inválida email={}", request.email.trim())
            throw ex
        }
    }

    @GetMapping("/me")
    @Operation(summary = "Obter usuário autenticado")
    fun me(@AuthenticationPrincipal userDetails: UserDetails): AuthenticatedUserResponse =
        authenticationUseCase.authenticatedUser(
            email = userDetails.username.orEmpty(),
            authorities = userDetails.authorities.map { it.authority.orEmpty() },
        ).toResponse()

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Encerrar sessão")
    fun logoutHandledBySpringSecurity() {
        // Spring Security handles this endpoint before the controller when authenticated.
    }

    private fun persistSecurityContext(
        authentication: Authentication,
        request: HttpServletRequest,
    ) {
        val context = SecurityContextHolder.createEmptyContext()
        context.authentication = authentication
        SecurityContextHolder.setContext(context)
        request.getSession(true).setAttribute(
            HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY,
            context,
        )
    }

    private fun Authentication.toResponse(): AuthenticatedUserResponse =
        authenticationUseCase.authenticatedUser(
            email = name.orEmpty(),
            authorities = authorities.map { it.authority.orEmpty() },
        ).toResponse()

    private fun AuthenticatedUserView.toResponse(): AuthenticatedUserResponse =
        AuthenticatedUserResponse(
            email = email,
            authorities = authorities,
        )
}

package com.bolt.desafio.config

import com.fasterxml.jackson.databind.ObjectMapper
import jakarta.servlet.http.HttpServletResponse
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.http.MediaType
import org.springframework.security.authentication.AuthenticationManager
import org.springframework.security.authentication.ProviderManager
import org.springframework.security.authentication.dao.DaoAuthenticationProvider
import org.springframework.security.config.annotation.web.builders.HttpSecurity
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity
import org.springframework.security.config.http.SessionCreationPolicy
import org.springframework.security.core.userdetails.UserDetailsService
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.security.web.AuthenticationEntryPoint
import org.springframework.security.web.SecurityFilterChain
import org.springframework.security.web.access.AccessDeniedHandler
import java.time.Instant

@Configuration
@EnableWebSecurity
class SecurityConfig(
    private val objectMapper: ObjectMapper,
) {
    @Bean
    fun securityFilterChain(http: HttpSecurity): SecurityFilterChain {
        http
            .csrf { csrf -> csrf.disable() }
            .headers { headers -> headers.frameOptions { it.sameOrigin() } }
            .sessionManagement { sessions -> sessions.sessionCreationPolicy(SessionCreationPolicy.IF_REQUIRED) }
            .authorizeHttpRequests { authorize ->
                authorize
                    .requestMatchers(
                        "/api/v1/auth/login",
                        "/swagger-ui.html",
                        "/swagger-ui/**",
                        "/v3/api-docs/**",
                        "/actuator/health",
                        "/h2-console/**",
                    ).permitAll()
                    .requestMatchers("/api/v1/auth/me", "/api/v1/auth/logout").authenticated()
                    .requestMatchers("/api/v1/customers/**").authenticated()
                    .anyRequest().authenticated()
            }
            .exceptionHandling { exceptions ->
                exceptions.authenticationEntryPoint(authenticationEntryPoint())
                exceptions.accessDeniedHandler(accessDeniedHandler())
            }
            .logout { logout ->
                logout.logoutUrl("/api/v1/auth/logout")
                logout.deleteCookies("JSESSIONID")
                logout.invalidateHttpSession(true)
                logout.clearAuthentication(true)
                logout.logoutSuccessHandler { _, response, _ ->
                    response.status = HttpServletResponse.SC_NO_CONTENT
                }
            }

        return http.build()
    }

    @Bean
    fun authenticationManager(userDetailsService: UserDetailsService, passwordEncoder: PasswordEncoder): AuthenticationManager {
        val provider = DaoAuthenticationProvider(userDetailsService)
        provider.setPasswordEncoder(passwordEncoder)
        return ProviderManager(provider)
    }

    @Bean
    fun passwordEncoder(): PasswordEncoder = BCryptPasswordEncoder()

    private fun authenticationEntryPoint(): AuthenticationEntryPoint =
        AuthenticationEntryPoint { request, response, _ ->
            writeSecurityError(response, HttpServletResponse.SC_UNAUTHORIZED, "Unauthorized", request.requestURI)
        }

    private fun accessDeniedHandler(): AccessDeniedHandler =
        AccessDeniedHandler { request, response, _ ->
            writeSecurityError(response, HttpServletResponse.SC_FORBIDDEN, "Forbidden", request.requestURI)
        }

    private fun writeSecurityError(response: HttpServletResponse, status: Int, error: String, path: String) {
        response.status = status
        response.contentType = MediaType.APPLICATION_JSON_VALUE
        objectMapper.writeValue(
            response.outputStream,
            mapOf(
                "timestamp" to Instant.now().toString(),
                "status" to status,
                "error" to error,
                "path" to path,
            ),
        )
    }
}

package com.bolt.desafio.adapter.inbound.web

import com.bolt.desafio.domain.exception.CustomerNotFoundException
import com.bolt.desafio.domain.exception.DomainException
import com.bolt.desafio.domain.exception.DuplicateDocumentException
import com.bolt.desafio.domain.exception.DuplicateInstallationException
import com.bolt.desafio.domain.exception.PostalCodeNotFoundException
import com.bolt.desafio.domain.exception.PostalCodeUnavailableException
import com.bolt.desafio.domain.exception.UnsupportedStateException
import jakarta.servlet.http.HttpServletRequest
import jakarta.validation.ConstraintViolationException
import org.slf4j.LoggerFactory
import org.springframework.http.HttpStatus
import org.springframework.http.ProblemDetail
import org.springframework.http.ResponseEntity
import org.springframework.security.authentication.BadCredentialsException
import org.springframework.web.bind.MethodArgumentNotValidException
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice
import org.springframework.web.servlet.resource.NoResourceFoundException
import java.net.URI
import java.time.Instant

@RestControllerAdvice
class GlobalExceptionHandler {
    private val logger = LoggerFactory.getLogger(javaClass)

    @ExceptionHandler(CustomerNotFoundException::class, PostalCodeNotFoundException::class)
    fun handleNotFound(ex: DomainException, request: HttpServletRequest): ResponseEntity<ProblemDetail> =
        problem(HttpStatus.NOT_FOUND, ex.message.orEmpty(), request)

    @ExceptionHandler(NoResourceFoundException::class)
    fun handleNoResourceFound(ex: NoResourceFoundException, request: HttpServletRequest): ResponseEntity<ProblemDetail> =
        problem(HttpStatus.NOT_FOUND, "Recurso não encontrado", request)

    @ExceptionHandler(DuplicateDocumentException::class, DuplicateInstallationException::class)
    fun handleConflict(ex: DomainException, request: HttpServletRequest): ResponseEntity<ProblemDetail> =
        problem(HttpStatus.CONFLICT, ex.message.orEmpty(), request)

    @ExceptionHandler(UnsupportedStateException::class)
    fun handleUnprocessable(ex: DomainException, request: HttpServletRequest): ResponseEntity<ProblemDetail> =
        problem(HttpStatus.UNPROCESSABLE_ENTITY, ex.message.orEmpty(), request)

    @ExceptionHandler(PostalCodeUnavailableException::class)
    fun handleUnavailable(ex: PostalCodeUnavailableException, request: HttpServletRequest): ResponseEntity<ProblemDetail> {
        logger.warn("Dependência externa indisponível path={} error={}", request.requestURI, ex.message)
        return problem(HttpStatus.SERVICE_UNAVAILABLE, ex.message.orEmpty(), request)
    }

    @ExceptionHandler(BadCredentialsException::class)
    fun handleBadCredentials(ex: BadCredentialsException, request: HttpServletRequest): ResponseEntity<ProblemDetail> =
        problem(HttpStatus.UNAUTHORIZED, "Credenciais inválidas", request)

    @ExceptionHandler(MethodArgumentNotValidException::class)
    fun handleValidation(ex: MethodArgumentNotValidException, request: HttpServletRequest): ResponseEntity<ProblemDetail> {
        val errors = ex.bindingResult.fieldErrors.associate { it.field to (it.defaultMessage ?: "inválido") }
        return problem(HttpStatus.BAD_REQUEST, "Payload inválido", request, mapOf("fields" to errors))
    }

    @ExceptionHandler(ConstraintViolationException::class)
    fun handleConstraintViolation(ex: ConstraintViolationException, request: HttpServletRequest): ResponseEntity<ProblemDetail> =
        problem(HttpStatus.BAD_REQUEST, ex.message.orEmpty(), request)

    @ExceptionHandler(Exception::class)
    fun handleUnexpected(ex: Exception, request: HttpServletRequest): ResponseEntity<ProblemDetail> {
        logger.error("Falha inesperada na requisição path={} method={}", request.requestURI, request.method, ex)
        return problem(HttpStatus.INTERNAL_SERVER_ERROR, "Erro interno inesperado", request)
    }

    private fun problem(
        status: HttpStatus,
        detail: String,
        request: HttpServletRequest,
        properties: Map<String, Any> = emptyMap(),
    ): ResponseEntity<ProblemDetail> {
        val problem = ProblemDetail.forStatusAndDetail(status, detail)
        problem.title = status.toPortugueseTitle()
        problem.type = URI.create("about:blank")
        problem.setProperty("timestamp", Instant.now())
        problem.setProperty("path", request.requestURI)
        properties.forEach(problem::setProperty)
        return ResponseEntity.status(status).body(problem)
    }

    private fun HttpStatus.toPortugueseTitle(): String =
        when (this) {
            HttpStatus.BAD_REQUEST -> "Requisição inválida"
            HttpStatus.UNAUTHORIZED -> "Não autorizado"
            HttpStatus.FORBIDDEN -> "Proibido"
            HttpStatus.NOT_FOUND -> "Não encontrado"
            HttpStatus.CONFLICT -> "Conflito"
            HttpStatus.UNPROCESSABLE_ENTITY -> "Entidade não processável"
            HttpStatus.SERVICE_UNAVAILABLE -> "Serviço indisponível"
            HttpStatus.INTERNAL_SERVER_ERROR -> "Erro interno"
            else -> reasonPhrase
        }
}

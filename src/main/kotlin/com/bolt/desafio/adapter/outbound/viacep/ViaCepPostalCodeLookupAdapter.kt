package com.bolt.desafio.adapter.outbound.viacep

import com.bolt.desafio.domain.model.Address
import com.bolt.desafio.domain.exception.PostalCodeNotFoundException
import com.bolt.desafio.domain.exception.PostalCodeUnavailableException
import com.bolt.desafio.application.port.outbound.AddressLookupRequest
import com.bolt.desafio.application.port.outbound.PostalCodeLookupPort
import io.github.resilience4j.circuitbreaker.CallNotPermittedException
import io.github.resilience4j.circuitbreaker.CircuitBreaker
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry
import io.github.resilience4j.retry.Retry
import io.github.resilience4j.retry.RetryRegistry
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Propagation
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.client.RestClient
import org.springframework.web.client.RestClientException
import org.springframework.web.client.body
import java.util.function.Supplier

@Component
class ViaCepPostalCodeLookupAdapter(
    private val viaCepRestClient: RestClient,
    circuitBreakerRegistry: CircuitBreakerRegistry,
    retryRegistry: RetryRegistry,
) : PostalCodeLookupPort {
    private val logger = LoggerFactory.getLogger(javaClass)
    private val viaCepCircuitBreaker = circuitBreakerRegistry.circuitBreaker("viacep")
    private val viaCepRetry = retryRegistry.retry("viacep")

    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    override fun resolve(request: AddressLookupRequest): Address {
        val normalizedZipCode = request.zipCode.onlyDigits()
        return try {
            val response = lookup(normalizedZipCode)
            if (response.erro == true) {
                logger.info("ViaCEP retornou não encontrado zipCode={}", normalizedZipCode)
                throw PostalCodeNotFoundException(normalizedZipCode)
            }
            response.toAddress(request)
        } catch (ex: PostalCodeNotFoundException) {
            throw ex
        } catch (ex: CallNotPermittedException) {
            logger.warn("Circuit breaker do ViaCEP aberto zipCode={}", normalizedZipCode)
            throw PostalCodeUnavailableException("Circuit breaker do ViaCEP está aberto para o CEP $normalizedZipCode", ex)
        } catch (ex: RestClientException) {
            logger.warn("Falha na requisição ao ViaCEP zipCode={} error={}", normalizedZipCode, ex.message)
            throw PostalCodeUnavailableException("ViaCEP indisponível para o CEP $normalizedZipCode", ex)
        }
    }

    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    fun lookup(zipCode: String): ViaCepResponse {
        val supplier = Supplier {
            viaCepCircuitBreaker.executeSupplier {
                viaCepRestClient.get()
                    .uri("/{cep}/json", zipCode)
                    .retrieve()
                    .body<ViaCepResponse>()
                    ?: throw RestClientException("ViaCEP retornou corpo vazio")
            }
        }
        return Retry.decorateSupplier(viaCepRetry, supplier).get()
    }

    private fun ViaCepResponse.toAddress(request: AddressLookupRequest): Address =
        Address(
            zipCode = cep.onlyDigits(),
            street = logradouro.orEmpty(),
            neighborhood = bairro.orEmpty(),
            city = localidade.orEmpty(),
            state = uf.orEmpty().uppercase(),
            number = request.number,
            complement = request.complement,
        )
}

data class ViaCepResponse(
    val cep: String = "",
    val logradouro: String? = null,
    val complemento: String? = null,
    val bairro: String? = null,
    val localidade: String? = null,
    val uf: String? = null,
    val erro: Boolean? = null,
)

fun String.onlyDigits(): String = filter(Char::isDigit)

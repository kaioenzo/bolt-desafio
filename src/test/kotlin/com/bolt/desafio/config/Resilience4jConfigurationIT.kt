package com.bolt.desafio.config

import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry
import io.github.resilience4j.retry.RetryRegistry
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.test.context.ActiveProfiles
import java.time.Duration

@SpringBootTest
@ActiveProfiles("test")
class Resilience4jConfigurationIT {
    @Autowired
    private lateinit var circuitBreakerRegistry: CircuitBreakerRegistry

    @Autowired
    private lateinit var retryRegistry: RetryRegistry

    @Test
    fun shouldLoadViaCepResilienceInstancesFromResilience4jConfiguration() {
        val circuitBreaker = circuitBreakerRegistry.circuitBreaker("viacep")
        val retry = retryRegistry.retry("viacep")

        assertThat(circuitBreaker.circuitBreakerConfig.minimumNumberOfCalls).isEqualTo(5)
        assertThat(circuitBreaker.circuitBreakerConfig.waitIntervalFunctionInOpenState.apply(1))
            .isEqualTo(Duration.ofMillis(30000).toMillis())
        assertThat(retry.retryConfig.maxAttempts).isEqualTo(3)
    }
}

package com.bolt.desafio.adapter.inbound.scheduler

import com.bolt.desafio.application.port.inbound.ProcessPendingCustomerAddressVerificationsUseCase
import com.bolt.desafio.config.AddressVerificationProperties
import org.slf4j.LoggerFactory
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Component

@Component
class CustomerAddressVerificationScheduler(
    private val useCase: ProcessPendingCustomerAddressVerificationsUseCase,
    private val properties: AddressVerificationProperties,
) {
    private val logger = LoggerFactory.getLogger(javaClass)

    @Scheduled(
        fixedDelayString = "\${app.address-verification.fixed-delay-ms:30000}",
        initialDelayString = "\${app.address-verification.initial-delay-ms:10000}",
    )
    fun processPendingAddressVerifications() {
        logger.debug("Disparando job de verificação de endereços pendentes batchSize={}", properties.batchSize)
        useCase.processPending(properties.batchSize)
    }
}

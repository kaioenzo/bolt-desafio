package com.bolt.desafio.adapter.outbound.messaging

import com.bolt.desafio.application.port.outbound.CustomerAnalysisMessage
import com.bolt.desafio.application.port.outbound.CustomerAnalysisPublisherPort
import com.bolt.desafio.application.port.outbound.InvalidCustomerAddressVerificationMessage
import com.bolt.desafio.application.port.outbound.InvalidCustomerAddressVerificationPublisherPort
import org.slf4j.LoggerFactory
import org.springframework.context.ApplicationEventPublisher
import org.springframework.stereotype.Component

@Component
class SpringCustomerAnalysisPublisherAdapter(
    private val applicationEventPublisher: ApplicationEventPublisher,
) : CustomerAnalysisPublisherPort {
    private val logger = LoggerFactory.getLogger(javaClass)

    override fun publish(message: CustomerAnalysisMessage) {
        applicationEventPublisher.publishEvent(CustomerAnalysisRequestedEvent(message))
        logger.info("Evento de análise do cliente publicado customerId={} topic={}", message.customerId, message.topic)
    }
}

@Component
class SpringInvalidCustomerAddressVerificationPublisherAdapter(
    private val applicationEventPublisher: ApplicationEventPublisher,
) : InvalidCustomerAddressVerificationPublisherPort {
    private val logger = LoggerFactory.getLogger(javaClass)

    override fun publish(message: InvalidCustomerAddressVerificationMessage) {
        applicationEventPublisher.publishEvent(InvalidCustomerAddressVerificationEvent(message))
        logger.info(
            "Evento de endereço inválido publicado customerId={} topic={} reason={}",
            message.customerId,
            message.topic,
            message.reason,
        )
    }
}
